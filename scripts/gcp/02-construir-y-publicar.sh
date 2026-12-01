#!/usr/bin/env bash
# Paso 2: Cloud Build construye las 4 imagenes, las sube a Artifact Registry
# y despliega la IA en Cloud Run (el mismo pipeline que usa el trigger de GitHub).
set -euo pipefail
source "$(dirname "$0")/config.sh"
cd "$(dirname "$0")/../.."
gcloud builds submit --config=cloudbuild.yaml \
  --substitutions="_REGION=${REGION},_CLUSTER=${CLUSTER}" .
echo "✅ Imagenes publicadas. Siguiente: ./scripts/gcp/03-desplegar-gke.sh"
