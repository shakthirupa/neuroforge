#!/usr/bin/env bash
set -euo pipefail
ns=${NAMESPACE:-neuroforge}
active=$(kubectl -n "$ns" get service nexus -o jsonpath='{.spec.selector.slot}')
previous=$(kubectl -n "$ns" get service nexus -o jsonpath='{.metadata.annotations.neuroforge\.io/previous-slot}')
case "$previous" in blue|green) ;; *) echo "No previous slot recorded" >&2; exit 1 ;; esac
if [ "$active" = "$previous" ]; then echo "Previous slot is already active" >&2; exit 1; fi
kubectl -n "$ns" rollout status "deployment/nexus-$previous" --timeout=120s
kubectl -n "$ns" patch service nexus --type merge -p "{\"spec\":{\"selector\":{\"app\":\"nexus\",\"slot\":\"$previous\"}}}"
kubectl -n "$ns" annotate service nexus "neuroforge.io/previous-slot=$active" --overwrite
echo "Traffic restored to $previous"
