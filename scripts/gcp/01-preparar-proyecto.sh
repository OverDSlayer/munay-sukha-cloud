#!/usr/bin/env bash
# Paso 1: APIs, Artifact Registry, cluster GKE Autopilot, cuentas de servicio e IAM.
set -euo pipefail
source "$(dirname "$0")/config.sh"
gcloud config set project "$PROJECT_ID"
PROJECT_NUMBER=$(gcloud projects describe "$PROJECT_ID" --format='value(projectNumber)')

echo ">>> Habilitando APIs..."
gcloud services enable container.googleapis.com artifactregistry.googleapis.com \
  cloudbuild.googleapis.com run.googleapis.com aiplatform.googleapis.com iam.googleapis.com

echo ">>> Artifact Registry ($REGISTRY)..."
gcloud artifacts repositories describe "$REPO" --location="$REGION" >/dev/null 2>&1 || \
  gcloud artifacts repositories create "$REPO" --repository-format=docker --location="$REGION" \
    --description="Imagenes de Munay & Sukha"

echo ">>> Cluster GKE Autopilot ($CLUSTER) - tarda ~10 min..."
gcloud container clusters describe "$CLUSTER" --region="$REGION" >/dev/null 2>&1 || \
  gcloud container clusters create-auto "$CLUSTER" --region="$REGION"

echo ">>> Cuentas de servicio (principio de minimo privilegio)..."
gcloud iam service-accounts describe "$GSA_BACKEND" >/dev/null 2>&1 || \
  gcloud iam service-accounts create munay-backend --display-name="Munay backend (GKE)"
gcloud iam service-accounts describe "$GSA_IA" >/dev/null 2>&1 || \
  gcloud iam service-accounts create munay-ia --display-name="Munay IA (Cloud Run)"

# La IA de Cloud Run solo puede usar Vertex AI (Gemini)
gcloud projects add-iam-policy-binding "$PROJECT_ID" \
  --member="serviceAccount:$GSA_IA" --role="roles/aiplatform.user" --condition=None >/dev/null

# Workload Identity: el ServiceAccount de Kubernetes "spring-ventas" actua como munay-backend
gcloud iam service-accounts add-iam-policy-binding "$GSA_BACKEND" \
  --role="roles/iam.workloadIdentityUser" \
  --member="serviceAccount:${PROJECT_ID}.svc.id.goog[${NAMESPACE}/spring-ventas]" >/dev/null

echo ">>> Permisos para Cloud Build (CI/CD hacia GKE y Cloud Run)..."
for SA in "${PROJECT_NUMBER}@cloudbuild.gserviceaccount.com" "${PROJECT_NUMBER}-compute@developer.gserviceaccount.com"; do
  for ROLE in roles/container.developer roles/artifactregistry.writer roles/run.admin roles/iam.serviceAccountUser roles/logging.logWriter; do
    gcloud projects add-iam-policy-binding "$PROJECT_ID" --member="serviceAccount:$SA" \
      --role="$ROLE" --condition=None >/dev/null 2>&1 || true
  done
done

echo "✅ Proyecto listo. Siguiente: ./scripts/gcp/02-construir-y-publicar.sh"
