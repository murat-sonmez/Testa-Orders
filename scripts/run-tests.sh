#!/usr/bin/env bash
# Testa runner için yardımcı: yalnızca verilen automationKey'lere ait JUnit testlerini çalıştırır.
#
#   scripts/run-tests.sh DEMO-ORD-001
#   scripts/run-tests.sh DEMO-LIFE-001 DEMO-LIFE-002
#
# Sonuçlar:
#   target/testa-results/results.json   (Testa sonuç sözleşmesi)
#   target/surefire-reports/TEST-*.xml  (standart JUnit XML)
#
# Çıkış kodları: 0 = tüm testler geçti, 1 = başarısız/hatalı test var (veya bilinmeyen anahtar),
#                2 = geçersiz kullanım (anahtar formatı hatalı / anahtar verilmedi).
set -euo pipefail

if [[ $# -eq 0 ]]; then
  echo "Kullanım: $0 DEMO-XXX-000 [DEMO-XXX-000 ...]" >&2
  exit 2
fi

# Keyfi komut veya tag ifadesi enjekte edilmesin diye format sıkı doğrulanır.
for key in "$@"; do
  if [[ ! "$key" =~ ^DEMO-[A-Z]+-[0-9]{3}$ ]]; then
    echo "Geçersiz automationKey formatı: '$key' (beklenen: DEMO-<ALAN>-<3 hane>)" >&2
    exit 2
  fi
done

cd "$(dirname "$0")/.."

groups=$(IFS='|'; echo "$*")
keys=$(IFS=','; echo "$*")

rm -rf target/surefire-reports target/testa-results

set +e
./mvnw -B -ntp test \
  -Dgroups="$groups" \
  -Dtesta.keys="$keys" \
  -Dsurefire.failIfNoSpecifiedTests=false
mvn_status=$?
set -e

results=target/testa-results/results.json
if [[ -f "$results" ]] && grep -q '"status" : "ERROR"' "$results"; then
  [[ $mvn_status -eq 0 ]] && mvn_status=1
fi
exit $mvn_status
