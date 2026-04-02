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

if ! command -v kubectl >/dev/null 2>&1; then
  echo "kubectl is required but was not found in PATH" >&2
  exit 1
fi

for file in \
  "${CONFIGMAP_FILE}" \
  "${POD_FILE}" \
  "${SERVICE_FILE}" \
  "${DEPLOYMENT_FILE}" \
  "${DAEMONSET_FILE}" \
  "${CRONJOB_FILE}"
do
  if [[ ! -f "${file}" ]]; then
    echo "Required manifest not found: ${file}" >&2
    exit 1
  fi
done

echo "Applying Kubernetes manifests..."
kubectl apply -f "${CONFIGMAP_FILE}"
kubectl apply -f "${POD_FILE}"
kubectl apply -f "${SERVICE_FILE}"
kubectl apply -f "${DEPLOYMENT_FILE}"
kubectl apply -f "${DAEMONSET_FILE}"
kubectl apply -f "${CRONJOB_FILE}"

echo
echo "Waiting for java-app-pod to become Ready..."
kubectl wait --for=condition=Ready pod/java-app-pod --timeout=180s

echo
echo "Waiting for deployment rollout..."
kubectl rollout status deployment/java-app-deployment --timeout=180s

echo
echo "Waiting for log-agent daemonset rollout..."
kubectl rollout status daemonset/log-agent --timeout=180s

echo
echo "Current workload status:"
kubectl get pods -o wide

echo
echo "CronJob status:"
kubectl get cronjob app-logs-archive

echo
echo "Deployment completed successfully."
