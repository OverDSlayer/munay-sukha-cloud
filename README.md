# Munay & Sukha — Arquitectura Cloud-Native en Kubernetes

Despliegue de microservicios orquestado con Helm sobre Minikube, incluyendo Spring Boot, Angular, MongoDB, Redis, Apache Spark (PySpark) y observabilidad con Prometheus + Grafana.

## Despliegue rápido

1. Iniciar clúster y addons:
    minikube start --driver=docker --memory=6144 --cpus=2
    minikube addons enable ingress
    minikube addons enable metrics-server

2. Desplegar aplicación, bases de datos y Spark:
    helm upgrade --install munay ./munay-chart -n munay-sukha --create-namespace

3. Desplegar Prometheus y Grafana:
    kubectl apply -f ./monitoring/monitoring-stack.yaml

4. Abrir túneles locales:
    kubectl port-forward -n ingress-nginx service/ingress-nginx-controller 8080:80
    kubectl port-forward -n monitoring service/grafana 3000:3000
