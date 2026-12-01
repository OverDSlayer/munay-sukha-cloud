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

---

## ☁️ Despliegue en Google Cloud (GKE Autopilot + Cloud Run + Gemini)

```
                 Internet
                    │
        Cloud Load Balancer (Ingress GCE, IP pública)
             │                         │
   ┌─────────┴──────── GKE Autopilot ──┴───────────────┐
   │  frontend-angular        spring-ventas (HPA 1→4)  │
   │                          │      │       │         │
   │                       Mongo   Redis   Prometheus  │
   │  CronJob Spark ETL                    + Grafana   │
   └──────────────────────────│────────────────────────┘
                              │ ID token (Workload Identity + roles/run.invoker)
                              ▼
                 Cloud Run: ia-recomendador  ──►  Vertex AI (Gemini)
                 (serverless, escala a cero)

   Cloud Build ──► Artifact Registry ──► GKE / Cloud Run   (CI/CD)
```

| Servicio de Google Cloud | Para qué lo usamos |
|---|---|
| **GKE Autopilot** | Corre los microservicios con el mismo Helm chart de Minikube |
| **Cloud Load Balancing** | Ingress `gce`: IP pública y health check a `/actuator/health` |
| **Artifact Registry** | Repositorio privado de imágenes Docker |
| **Cloud Build** | CI/CD: construye, publica y hace *rolling update* |
| **Cloud Run** | Microservicio de IA serverless (`ia-recomendador/`) |
| **Vertex AI (Gemini)** | Recomendaciones personalizadas en la página *Tu Bienestar* |
| **IAM + Workload Identity** | Sin llaves JSON: cada servicio tiene su propia cuenta con mínimo privilegio |

### Pasos (desde Cloud Shell)

```bash
export PROJECT_ID=mi-proyecto      # tu proyecto con créditos
./scripts/gcp/01-preparar-proyecto.sh   # APIs, Artifact Registry, GKE, IAM (~10 min)
./scripts/gcp/02-construir-y-publicar.sh  # Cloud Build + Cloud Run (~8 min)
./scripts/gcp/03-desplegar-gke.sh         # Helm + monitoreo + IP pública
./scripts/gcp/04-demo-carga.sh iniciar    # demo de autoescalado
./scripts/gcp/99-limpiar.sh               # ⚠️ al terminar, para no gastar créditos
```

Guion de la presentación: [docs/GUION-DEMO.md](docs/GUION-DEMO.md)

> Si la IA no está configurada o falla, el backend responde con recomendaciones
> por reglas locales, así la tienda nunca se rompe (también funciona en Minikube).
