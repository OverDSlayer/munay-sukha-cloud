#!/usr/bin/env bash
# Paso 3: instala el chart en GKE, conecta el backend con la IA y levanta Prometheus + Grafana.
set -euo pipefail
source "$(dirname "$0")/config.sh"
cd "$(dirname "$0")/../.."

gcloud container clusters get-credentials "$CLUSTER" --region="$REGION"

IA_URL=$(gcloud run services describe ia-recomendador --region="$REGION" --format='value(status.url)')
echo ">>> IA en Cloud Run: $IA_URL"

# Solo el backend (via Workload Identity) puede invocar la IA: el servicio no es publico
gcloud run services add-iam-policy-binding ia-recomendador --region="$REGION" \
  --member="serviceAccount:$GSA_BACKEND" --role="roles/run.invoker" >/dev/null

helm upgrade --install munay ./munay-chart -n "$NAMESPACE" --create-namespace \
  -f munay-chart/values-gke.yaml \
  --set backend.image="${REGISTRY}/spring-ventas:latest" \
  --set frontend.image="${REGISTRY}/frontend:latest" \
  --set spark.image="${REGISTRY}/spark-etl:latest" \
  --set serviceAccount.gcpServiceAccount="$GSA_BACKEND" \
  --set ia.serviceUrl="$IA_URL"

kubectl apply -f monitoring/monitoring-stack.yaml

echo ">>> Esperando la IP publica del Load Balancer (5-10 min la primera vez)..."
for i in $(seq 1 60); do
  IP=$(kubectl get ingress munay-ingress -n "$NAMESPACE" -o jsonpath='{.status.loadBalancer.ingress[0].ip}' 2>/dev/null || true)
  [[ -n "$IP" ]] && break
  sleep 15
done

echo ""
echo "✅ Tienda en Internet:  http://${IP:-<aun-sin-ip>}"
echo "   (si da 502, espera unos minutos a que el health check del LB pase a verde)"
echo "   Grafana:  kubectl port-forward -n monitoring svc/grafana 3000:3000  ->  http://localhost:3000"
