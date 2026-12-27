#!/usr/bin/env bash
set -euo pipefail
image=${1:?Usage: bash scripts/promote.sh IMAGE}
ns=${NAMESPACE:-neuroforge}
active=$(kubectl -n "$ns" get service nexus -o jsonpath='{.spec.selector.slot}')
case "$active" in
  blue) next=green ;;
  green) next=blue ;;
  *) echo "Unexpected active slot: $active" >&2; exit 1 ;;
esac
kubectl -n "$ns" set image "deployment/nexus-$next" "backend=$image"
kubectl -n "$ns" rollout status "deployment/nexus-$next" --timeout=300s
kubectl -n "$ns" annotate service nexus "neuroforge.io/previous-slot=$active" --overwrite
kubectl -n "$ns" patch service nexus --type merge -p "{\"spec\":{\"selector\":{\"app\":\"nexus\",\"slot\":\"$next\"}}}"
echo "Traffic switched from $active to $next"
