"""
ia-recomendador — Microservicio serverless (Cloud Run) de Munay & Sukha.

Recibe el estado de bienestar del cliente y el catalogo, y le pide a Gemini
(Vertex AI) un mensaje breve + 3 productos EXACTOS del catalogo.
Se autentica con la cuenta de servicio de Cloud Run (sin API keys en el codigo).
"""
import json
import logging
import os

from flask import Flask, jsonify, request
from google import genai
from google.genai import types

PROJECT = os.getenv("GOOGLE_CLOUD_PROJECT")
LOCATION = os.getenv("GOOGLE_CLOUD_LOCATION", "global")
MODEL = os.getenv("GEMINI_MODEL", "gemini-3.5-flash")

logging.basicConfig(level=logging.INFO)
app = Flask(__name__)
_client = None


def client():
    global _client
    if _client is None:
        _client = genai.Client(vertexai=True, project=PROJECT, location=LOCATION)
    return _client


ESQUEMA = {
    "type": "OBJECT",
    "properties": {
        "mensaje": {"type": "STRING"},
        "nombresProductosIA": {"type": "ARRAY", "items": {"type": "STRING"}},
    },
    "required": ["mensaje", "nombresProductosIA"],
}


def construir_prompt(texto, catalogo):
    lineas = "\n".join(
        f"- {p.get('nombre')} ({p.get('categoria')}, S/ {p.get('precio')}): {p.get('descripcion')}"
        for p in catalogo
    )
    return (
        "Eres el especialista de bienestar de Munay & Sukha, una tienda peruana de "
        "snacks andinos saludables y macetas artesanales.\n"
        f"Situacion del cliente: {texto}\n\n"
        f"Catalogo disponible:\n{lineas}\n\n"
        "Responde en español peruano, cálido y breve (máximo 2 oraciones) en 'mensaje'. "
        "En 'nombresProductosIA' devuelve exactamente 3 nombres copiados textualmente del catálogo. "
        "No des diagnósticos médicos."
    )


@app.get("/")
def salud():
    return jsonify(servicio="ia-recomendador", modelo=MODEL, estado="ok")


@app.post("/recomendar")
def recomendar():
    data = request.get_json(silent=True) or {}
    texto = str(data.get("texto", ""))[:2000]
    catalogo = data.get("catalogo") or []
    if not catalogo:
        return jsonify(error="catalogo vacio"), 400

    resp = client().models.generate_content(
        model=MODEL,
        contents=construir_prompt(texto, catalogo),
        config=types.GenerateContentConfig(
            temperature=0.7,
            response_mime_type="application/json",
            response_schema=ESQUEMA,
        ),
    )
    resultado = json.loads(resp.text)

    # Solo aceptamos nombres que existan en el catalogo real
    validos = {p.get("nombre") for p in catalogo}
    nombres = [n for n in resultado.get("nombresProductosIA", []) if n in validos][:3]

    logging.info("Recomendacion generada con %s: %s", MODEL, nombres)
    return jsonify(mensaje=resultado.get("mensaje", ""), nombresProductosIA=nombres, modelo=MODEL)


if __name__ == "__main__":
    app.run(host="0.0.0.0", port=int(os.getenv("PORT", "8080")))
