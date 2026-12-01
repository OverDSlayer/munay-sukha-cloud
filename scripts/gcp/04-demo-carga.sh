#!/usr/bin/env bash
# Paso 4 (demo en vivo): genera trafico para que el HPA escale spring-ventas.
#   ./04-demo-carga.sh iniciar   -> arranca el generador
#   ./04-demo-carga.sh ver       -> muestra HPA y pods en vivo
#   ./04-demo-carga.sh detener   -> apaga el generador y repone el stock
set -euo pipefail
source "$(dirname "$0")/config.sh"
cd "$(dirname "$0")/../.."
case "${1:-iniciar}" in
  iniciar) kubectl apply -n "$NAMESPACE" -f demo/generador-carga.yaml
           echo "Carga iniciada. En 1-2 min mira Grafana o: $0 ver" ;;
  ver)     kubectl get hpa,pods -n "$NAMESPACE" -l 'app in (spring-ventas)' -w ;;
  detener) kubectl delete -n "$NAMESPACE" -f demo/generador-carga.yaml --ignore-not-found
           kubectl run reset-stock -n "$NAMESPACE" --rm -i --restart=Never --image=curlimages/curl -- \
             -s -X POST "http://spring-ventas:8080/api/ventas/reset-stock?cantidad=500"
           echo ""; echo "Carga detenida. El HPA bajara a 1 pod en ~5 min." ;;
  *) echo "Uso: $0 {iniciar|ver|detener}"; exit 1 ;;
esac
