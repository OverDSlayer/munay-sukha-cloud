# 🎬 Guion de la demo final — Munay & Sukha en Google Cloud

Duración sugerida: **10–12 minutos**. Tener abiertas antes de empezar:
1. La tienda: `http://<IP-del-Load-Balancer>`
2. Grafana: `kubectl port-forward -n monitoring svc/grafana 3000:3000` → http://localhost:3000 (admin/admin)
3. Consola de GCP: GKE → Cargas de trabajo, Cloud Run, Cloud Build
4. Una terminal en Cloud Shell

---

## 1. Arquitectura (1 min)
Mostrar el diagrama del README. Idea clave: **GKE para lo que está siempre activo,
Cloud Run para lo que es esporádico** (la IA escala a cero y no cuesta si nadie la usa).

## 2. La tienda en Internet (1 min)
- Abrir la IP pública → Catálogo → agregar al carrito → Checkout.
- Ir a **📦 Mis Pedidos**: el pedido quedó guardado en MongoDB dentro de GKE.

## 3. IA con Gemini en Cloud Run (2 min) ✨
- Ir a **❤️ Tu Bienestar**, poner peso y altura → *Calcular*.
- Aparece el mensaje y la etiqueta **"Generado con Gemini · Google Cloud Run"** con 3 productos.
- En la consola: **Cloud Run → ia-recomendador → Registros**: se ve la petición.
- Explicar seguridad: el servicio **no es público** (`--no-allow-unauthenticated`).
  Solo el backend puede llamarlo, gracias a **Workload Identity** + `roles/run.invoker`.
  Probar en vivo que desde fuera da 403:
  ```bash
  curl -i $(gcloud run services describe ia-recomendador --region us-central1 --format='value(status.url)')
  ```

## 4. Autoescalado en vivo (3 min) 📈
```bash
./scripts/gcp/04-demo-carga.sh iniciar
./scripts/gcp/04-demo-carga.sh ver      # en otra pestaña
```
- En Grafana: sube **Tráfico HTTP**, **CPU** y **Ventas exitosas**.
- En 1–2 min el **HPA** pasa de 1 → 2 → 3/4 pods (panel "Pods Activos").
- Autopilot crea nodos solo si hacen falta: no administramos máquinas.
- Cuando el stock llega a 0 aparecen las **ventas rechazadas** (Redis atómico).
```bash
./scripts/gcp/04-demo-carga.sh detener  # repone stock
```

## 5. CI/CD con Cloud Build (2 min) 🚀
- Cambiar algo visible (por ejemplo un texto en `home.html`), hacer commit y push
  (con trigger) o ejecutar `./scripts/gcp/02-construir-y-publicar.sh`.
- Mostrar el build en **Cloud Build → Historial**: 4 imágenes en paralelo → Artifact Registry
  → Cloud Run → *rolling update* en GKE sin downtime.
- Recargar la tienda: el cambio ya está en producción.

## 6. Analítica con Spark (1 min, opcional)
```bash
kubectl create job --from=cronjob/munay-spark-etl etl-demo -n munay-sukha
kubectl logs -f job/etl-demo -n munay-sukha
```
Muestra el resumen por categoría calculado con PySpark.

## 7. Cierre (30 s)
Costos: Autopilot cobra por pod y Cloud Run por petición. Al terminar:
`./scripts/gcp/99-limpiar.sh`.

---

### Si algo falla en vivo
| Síntoma | Solución |
|---|---|
| La IP da **502** | El Load Balancer tarda 5–10 min en marcar sano el backend: desplegar con anticipación |
| Bienestar muestra "🌿 Recomendación Munay" en vez de Gemini | La IA cayó al plan B. Revisar `kubectl logs deploy/spring-ventas -n munay-sukha` y que el paso 3 haya dado el rol `run.invoker` |
| El HPA no escala | `kubectl get hpa -n munay-sukha`: si dice `<unknown>`, esperar 1 min a que haya métricas |
