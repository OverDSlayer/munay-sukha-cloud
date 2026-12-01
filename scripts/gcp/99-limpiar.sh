#!/usr/bin/env bash
# Borra todo lo creado para no seguir gastando creditos despues de la demo.
set -euo pipefail
source "$(dirname "$0")/config.sh"
read -r -p "Esto BORRA el cluster $CLUSTER, el servicio de IA y las imagenes de $PROJECT_ID. ¿Seguro? (si/no) " R
[[ "$R" == "si" ]] || { echo "Cancelado."; exit 0; }
gcloud container clusters delete "$CLUSTER" --region="$REGION" --quiet || true
gcloud run services delete ia-recomendador --region="$REGION" --quiet || true
gcloud artifacts repositories delete "$REPO" --location="$REGION" --quiet || true
echo "✅ Recursos eliminados."
