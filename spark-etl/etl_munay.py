import os
from datetime import datetime, timezone
from pymongo import MongoClient
import redis
from pyspark.sql import SparkSession
from pyspark.sql import functions as F

MONGO_URI = os.getenv("MONGO_URI", "mongodb://mongo-catalogo:27017/")
MONGO_DB = os.getenv("MONGO_DB", "munay_catalogo")
REDIS_HOST = os.getenv("REDIS_HOST", "redis-stock")
REDIS_PORT = int(os.getenv("REDIS_PORT", "6379"))

def main():
    print("=== [SPARK ETL] Iniciando extraccion desde MongoDB y Redis ===")
    mongo_client = MongoClient(MONGO_URI, serverSelectionTimeoutMS=5000)
    db = mongo_client[MONGO_DB]
    redis_client = redis.Redis(host=REDIS_HOST, port=REDIS_PORT, decode_responses=True)

    productos_raw = list(db["productos"].find({}, {"_id": 1, "nombre": 1, "categoria": 1, "precio": 1, "destacado": 1}))
    if not productos_raw:
        print("No se encontraron productos en MongoDB. Finalizando ETL.")
        return

    registros = []
    for p in productos_raw:
        prod_id = int(p["_id"])
        stock_actual = int(redis_client.get(f"stock:{prod_id}") or 0)
        vendidos_estimados = max(0, 500 - stock_actual)
        registros.append({
            "producto_id": prod_id,
            "nombre": p.get("nombre", ""),
            "categoria": p.get("categoria", "General"),
            "precio": float(p.get("precio", 0.0)),
            "destacado": bool(p.get("destacado", False)),
            "stock_actual": stock_actual,
            "unidades_vendidas": vendidos_estimados
        })

    spark = (
        SparkSession.builder
        .appName("MunaySukha-Analytics-ETL")
        .master("local[2]")
        .config("spark.driver.memory", "512m")
        .config("spark.ui.enabled", "false")
        .getOrCreate()
    )
    spark.sparkContext.setLogLevel("WARN")

    df = spark.createDataFrame(registros)

    df_enriquecido = (
        df.withColumn("valor_inventario", F.round(F.col("precio") * F.col("stock_actual"), 2))
          .withColumn("ingresos_estimados", F.round(F.col("precio") * F.col("unidades_vendidas"), 2))
          .withColumn(
              "alerta_stock",
              F.when(F.col("stock_actual") < 50, "CRITICO")
               .when(F.col("stock_actual") < 150, "BAJO")
               .otherwise("OPTIMO")
          )
    )

    print("\n--- DETALLE DE INVENTARIO Y VENTAS POR PRODUCTO ---")
    df_enriquecido.select(
        "producto_id", "nombre", "categoria", "precio", "stock_actual",
        "unidades_vendidas", "valor_inventario", "ingresos_estimados", "alerta_stock"
    ).show(truncate=False)

    df_resumen = (
        df_enriquecido.groupBy("categoria")
        .agg(
            F.count("producto_id").alias("total_skus"),
            F.sum("stock_actual").alias("stock_total"),
            F.sum("unidades_vendidas").alias("unidades_vendidas_total"),
            F.round(F.sum("valor_inventario"), 2).alias("valorizacion_total_soles"),
            F.round(F.sum("ingresos_estimados"), 2).alias("ingresos_totales_soles"),
            F.round(F.avg("precio"), 2).alias("ticket_promedio_soles")
        )
    )

    print("--- RESUMEN EJECUTIVO POR CATEGORIA ---")
    df_resumen.show(truncate=False)

    resumen_docs = [row.asDict() for row in df_resumen.collect()]
    productos_docs = [row.asDict() for row in df_enriquecido.collect()]

    reporte = {
        "ejecutado_en": datetime.now(timezone.utc).isoformat(),
        "motor": "Apache Spark 3.5.3 (PySpark)",
        "resumen_categorias": resumen_docs,
        "detalle_productos": productos_docs
    }
    db["analitica_spark"].insert_one(reporte)
    print("=== [SPARK ETL] Reporte guardado exitosamente en MongoDB (coleccion: analitica_spark) ===")

    spark.stop()
    mongo_client.close()

if __name__ == "__main__":
    main()
