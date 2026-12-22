#!/usr/bin/env bash

set -euo pipefail

IMAGE_NAME="${1:-personal-finance:final}"
TEST_USER="e2euser"
TEST_PASSWORD="Test$(openssl rand -hex 16)A9"

echo "========================================"
echo "Personal Finance E2E Test"
echo "========================================"
echo "Docker image: $IMAGE_NAME"

echo "Starting application container..."

OUTPUT=$(timeout 60s docker run --rm -i "$IMAGE_NAME" --cli <<EOF
register
$TEST_USER
$TEST_PASSWORD
login
$TEST_USER
$TEST_PASSWORD
category-add
1
Зарплата
category-add
2
Продукты
income
1
10000
2026-01-15
Заработная плата
expense
1
3000
2026-01-16
Покупка продуктов
stats



exit
EOF
)

unset TEST_PASSWORD

check_result() {
    local expected="$1"
    local description="$2"

    if grep -Fq -- "$expected" <<< "$OUTPUT"; then
        echo "[PASS] $description"
    else
        echo "[FAIL] $description"
        exit 1
    fi
}

check_result "Выполнен вход: $TEST_USER" \
    "User registration and login"

check_result "Доходы по выборке: 10000.00" \
    "Income equals 10000.00"

check_result "Расходы по выборке: 3000.00" \
    "Expenses equal 3000.00"

check_result "Баланс кошелька за всё время: 7000.00" \
    "Wallet balance equals 7000.00"

check_result "До свидания!" \
    "Application shutdown"

echo "========================================"
echo "E2E TEST PASSED"
echo "========================================"