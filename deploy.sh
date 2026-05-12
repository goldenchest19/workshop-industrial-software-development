#!/usr/bin/env bash

set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
INFRA_DIR="${ROOT_DIR}/devops-infra"

CONFIGMAP_FILE="${INFRA_DIR}/configmap.yaml"
POD_FILE="${INFRA_DIR}/pod.yaml"
SERVICE_FILE="${INFRA_DIR}/service.yaml"
DEPLOYMENT_FILE="${INFRA_DIR}/deployment-with-hostpath.yaml"
DAEMONSET_FILE="${INFRA_DIR}/daemonset.yaml"
CRONJOB_FILE="${INFRA_DIR}/cronjob.yaml"
ISTIO_GATEWAY_FILE="${INFRA_DIR}/istio-gateway.yaml"
ISTIO_VIRTUALSERVICE_FILE="${INFRA_DIR}/istio-virtualservice.yaml"
ISTIO_DESTINATIONRULE_FILE="${INFRA_DIR}/istio-destinationrule.yaml"
MONITORING_NAMESPACE_FILE="${INFRA_DIR}/monitoring-namespace.yaml"
PROMETHEUS_RBAC_FILE="${INFRA_DIR}/prometheus-rbac.yaml"
PROMETHEUS_CONFIG_FILE="${INFRA_DIR}/prometheus-configmap.yaml"
PROMETHEUS_DEPLOYMENT_FILE="${INFRA_DIR}/prometheus-deployment.yaml"
PROMETHEUS_SERVICE_FILE="${INFRA_DIR}/prometheus-service.yaml"
PROMETHEUS_NAMESPACE="monitoring"

if ! command -v kubectl >/dev/null 2>&1; then
  echo "kubectl is required but was not found in PATH" >&2
  exit 1
fi

if ! command -v istioctl >/dev/null 2>&1; then
  echo "istioctl is required but was not found in PATH" >&2
  exit 1
fi

if ! command -v minikube >/dev/null 2>&1; then
  echo "minikube is required but was not found in PATH" >&2
  exit 1
fi

if ! command -v docker >/dev/null 2>&1; then
  echo "docker is required but was not found in PATH" >&2
  exit 1
fi

for file in \
  "${CONFIGMAP_FILE}" \
  "${POD_FILE}" \
  "${SERVICE_FILE}" \
  "${DEPLOYMENT_FILE}" \
  "${DAEMONSET_FILE}" \
  "${CRONJOB_FILE}" \
  "${ISTIO_GATEWAY_FILE}" \
  "${ISTIO_VIRTUALSERVICE_FILE}" \
  "${ISTIO_DESTINATIONRULE_FILE}" \
  "${MONITORING_NAMESPACE_FILE}" \
  "${PROMETHEUS_RBAC_FILE}" \
  "${PROMETHEUS_CONFIG_FILE}" \
  "${PROMETHEUS_DEPLOYMENT_FILE}" \
  "${PROMETHEUS_SERVICE_FILE}"
do
  if [[ ! -f "${file}" ]]; then
    echo "Required manifest not found: ${file}" >&2
    exit 1
  fi
done

echo "Building application artifact..."
./gradlew bootJar

echo
echo "Building Docker image inside Minikube..."
eval "$(minikube docker-env --shell bash)"
docker build -t java-app:1.0 .

echo
echo "Installing or updating Istio..."
istioctl install --set profile=demo -y

echo
echo "Waiting for Istio control plane..."
kubectl wait --for=condition=Available deployment/istiod -n istio-system --timeout=180s
kubectl wait --for=condition=Available deployment/istio-ingressgateway -n istio-system --timeout=180s

echo
echo "Enabling sidecar injection for the default namespace..."
kubectl label namespace default istio-injection=enabled --overwrite

echo "Applying Kubernetes manifests..."
kubectl delete virtualservice java-app-virtualservice --ignore-not-found
kubectl apply -f "${CONFIGMAP_FILE}"
kubectl apply -f "${POD_FILE}"
kubectl apply -f "${SERVICE_FILE}"
kubectl apply -f "${DEPLOYMENT_FILE}"
kubectl apply -f "${DAEMONSET_FILE}"
kubectl apply -f "${CRONJOB_FILE}"
kubectl apply -f "${ISTIO_GATEWAY_FILE}"
kubectl apply -f "${ISTIO_VIRTUALSERVICE_FILE}"
kubectl apply -f "${ISTIO_DESTINATIONRULE_FILE}"
kubectl apply -f "${MONITORING_NAMESPACE_FILE}"
kubectl apply -f "${PROMETHEUS_RBAC_FILE}"
kubectl apply -f "${PROMETHEUS_CONFIG_FILE}"
kubectl apply -f "${PROMETHEUS_DEPLOYMENT_FILE}"
kubectl apply -f "${PROMETHEUS_SERVICE_FILE}"

echo
echo "Waiting for java-app-pod to become Ready..."
kubectl wait --for=condition=Ready pod/java-app-pod --timeout=180s

echo
echo "Waiting for deployment rollout..."
kubectl rollout restart deployment/java-app-deployment
kubectl rollout status deployment/java-app-deployment --timeout=180s

echo
echo "Waiting for log-agent daemonset rollout..."
kubectl rollout status daemonset/log-agent --timeout=180s

if kubectl get deployment -n istio-system istio-ingressgateway >/dev/null 2>&1; then
  echo
  echo "Restarting istio-ingressgateway to pick up the latest routing config..."
  kubectl rollout restart deployment -n istio-system istio-ingressgateway
  kubectl rollout status deployment -n istio-system istio-ingressgateway --timeout=180s
fi

echo
echo "Waiting for Prometheus rollout..."
kubectl rollout status deployment/prometheus -n "${PROMETHEUS_NAMESPACE}" --timeout=300s

echo
echo "Current workload status:"
kubectl get pods -o wide

echo
echo "Monitoring status:"
kubectl get pods -n "${PROMETHEUS_NAMESPACE}"

echo
echo "CronJob status:"
kubectl get cronjob app-logs-archive

echo
echo "Deployment completed successfully."
