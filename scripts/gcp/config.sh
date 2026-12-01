#!/usr/bin/env bash
# Configuracion comun. Cambia PROJECT_ID por el de tu proyecto de Google Cloud.
export PROJECT_ID="${PROJECT_ID:-$(gcloud config get-value project 2>/dev/null)}"
export REGION="${REGION:-us-central1}"
export CLUSTER="${CLUSTER:-munay-cluster}"
export REPO="munay"
export NAMESPACE="munay-sukha"
export REGISTRY="${REGION}-docker.pkg.dev/${PROJECT_ID}/${REPO}"
export GSA_BACKEND="munay-backend@${PROJECT_ID}.iam.gserviceaccount.com"
export GSA_IA="munay-ia@${PROJECT_ID}.iam.gserviceaccount.com"

if [[ -z "$PROJECT_ID" ]]; then
  echo "ERROR: define PROJECT_ID (export PROJECT_ID=mi-proyecto) o ejecuta: gcloud config set project mi-proyecto" >&2
  exit 1
fi
