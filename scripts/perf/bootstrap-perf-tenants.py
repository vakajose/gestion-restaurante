#!/usr/bin/env python3
"""
Bootstrap idempotente de tenants de prueba (RESTAURANT + GYM) para la suite k6 (PB-101 / TASK-1048).
Usa únicamente la biblioteca estándar de Python 3.
"""
import json
import os
import sys
import time
import urllib.error
import urllib.request
import uuid


BASE_URL = os.environ.get("API_BASE_URL", "http://localhost").rstrip("/")
INTERNAL_BASE_URL = os.environ.get("INTERNAL_BASE_URL", "http://backend:8080").rstrip("/")
PLATFORM_USER = os.environ.get("PLATFORM_ADMIN_USERNAME", "superadmin")
PLATFORM_PASS = os.environ.get("PLATFORM_ADMIN_PASSWORD", "SuperAdminLocal123!")
OUT_FILE = os.environ.get("PERF_ENV_FILE", "/tmp/k6-results/perf-env.json")


def api(method, path, payload=None, token=None, expected=(200, 201)):
    url = f"{BASE_URL}{path}"
    data = json.dumps(payload).encode("utf-8") if payload is not None else None
    headers = {"Content-Type": "application/json", "Accept": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=20) as resp:
            raw = resp.read().decode("utf-8")
            body = json.loads(raw) if raw else None
            if resp.status not in expected:
                raise RuntimeError(f"{method} {path} -> HTTP {resp.status}: {raw}")
            return resp.status, body
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", errors="replace")
        if e.code in expected:
            return e.code, (json.loads(raw) if raw else None)
        raise RuntimeError(f"{method} {path} -> HTTP {e.code}: {raw}") from e


def wait_for_health():
    for _ in range(30):
        try:
            code, body = api("GET", "/actuator/health", expected=(200,))
            if code == 200 and body and body.get("status") == "UP":
                return
        except Exception:
            pass
        time.sleep(2)
    raise RuntimeError(f"Backend health not UP at {BASE_URL}/actuator/health")


def main():
    wait_for_health()

    _, plat_login = api(
        "POST",
        "/api/v1/backoffice/auth/login",
        {"login": PLATFORM_USER, "password": PLATFORM_PASS},
    )
    platform_token = plat_login["accessToken"]

    suffix = uuid.uuid4().hex[:6]

    # 1. Tenant RESTAURANT para E1, E2, E3
    rest_slug = f"perf-rest-{suffix}"
    rest_user = "perfadmin"
    rest_pass = os.environ.get("PERF_TENANT_PASSWORD") or f"Perf-{uuid.uuid4().hex[:10]}!9A"
    _, rest_onb = api(
        "POST",
        "/api/v1/backoffice/tenants",
        {
            "company": {
                "legalName": f"Perf Restaurant {suffix}",
                "slug": rest_slug,
                "nitOrTaxId": f"900{suffix[:5]}",
            },
            "branch": {
                "name": "Sede Perf Rest",
                "address": "Av. Central 100",
                "phone": "70000001",
                "timezone": "America/La_Paz",
                "currency": "BOB",
            },
            "businessVertical": "RESTAURANT",
            "businessTemplate": "FAST_FOOD",
            "includeDemoCatalog": False,
            "adminUser": {
                "fullName": "Perf Admin Rest",
                "username": rest_user,
                "email": f"perf.{suffix}@rest.local",
                "password": rest_pass,
            },
        },
        token=platform_token,
    )
    rest_tenant_id = rest_onb["tenantId"]
    rest_branch_id = rest_onb["branchId"]
    rest_token = rest_onb["accessToken"]
    rest_refresh = rest_onb["refreshToken"]

    # Escalar a MONTHLY_PRO para evitar tope TRIAL de 2000 órdenes durante rampa 300 VUs
    api(
        "POST",
        f"/api/v1/backoffice/tenants/{rest_tenant_id}/subscription/assign-plan",
        {"planCode": "MONTHLY_PRO", "markAsPaid": True},
        token=platform_token,
    )

    _, cat = api(
        "POST",
        "/api/v1/catalog/categories",
        {"name": "Perf Combos", "codePrefix": "PRF"},
        token=rest_token,
    )
    dishes = []
    for d_idx in range(10):
        price = round(25.00 + d_idx * 2.50, 2)
        _, dish = api(
            "POST",
            "/api/v1/catalog/dishes",
            {
                "name": f"Plato Stress Test {d_idx + 1:02d}",
                "categoryId": cat["id"],
                "code": f"PRF-{suffix[:4]}-{d_idx + 1:02d}",
                "salePrice": price,
                "inventoryStrategy": "COMMERCIAL_NO_INVENTORY",
                "itemType": "PHYSICAL_PRODUCT",
                "branchId": rest_branch_id,
            },
            token=rest_token,
        )
        dishes.append({"id": dish["id"], "price": price})
    _, shift = api(
        "POST",
        "/api/v1/finance/shifts/open",
        {"branchId": rest_branch_id, "initialCash": 500.00},
        token=rest_token,
    )

    # 2. Tenant GYM para E4
    gym_slug = f"perf-gym-{suffix}"
    gym_user = "perfgym"
    gym_pass = os.environ.get("PERF_TENANT_PASSWORD") or f"Perf-{uuid.uuid4().hex[:10]}!9A"
    _, gym_onb = api(
        "POST",
        "/api/v1/backoffice/tenants",
        {
            "company": {
                "legalName": f"Perf Gym {suffix}",
                "slug": gym_slug,
                "nitOrTaxId": f"910{suffix[:5]}",
            },
            "branch": {
                "name": "Sede Perf Gym",
                "address": "Av. Fitness 200",
                "phone": "70000002",
                "timezone": "America/La_Paz",
                "currency": "BOB",
            },
            "businessVertical": "GYM",
            "businessTemplate": "TRADITIONAL",
            "includeDemoCatalog": False,
            "adminUser": {
                "fullName": "Perf Admin Gym",
                "username": gym_user,
                "email": f"perf.{suffix}@gym.local",
                "password": gym_pass,
            },
        },
        token=platform_token,
    )
    gym_tenant_id = gym_onb["tenantId"]
    gym_branch_id = gym_onb["branchId"]
    gym_token = gym_onb["accessToken"]

    api(
        "POST",
        f"/api/v1/backoffice/tenants/{gym_tenant_id}/subscription/assign-plan",
        {"planCode": "MONTHLY_PRO", "markAsPaid": True},
        token=platform_token,
    )

    # Desactivar antipassback estricto para permitir re-check-ins masivos bajo carga
    api(
        "PATCH",
        "/api/v1/parameters/gym.access_antipassback_minutes",
        {"scope": "TENANT", "value": "0"},
        token=gym_token,
        expected=(200, 204),
    )

    _, plan = api(
        "POST",
        "/api/v1/subscription-plans",
        {
            "name": "Plan Perf Ilimitado",
            "planMode": "DURATION",
            "durationDays": 30,
            "branchScope": "ALL_BRANCHES",
            "allowFreeze": False,
            "maxFreezeDays": 0,
        },
        token=gym_token,
    )

    customers = []
    for idx in range(40):
        _, cust = api(
            "POST",
            "/api/v1/customers",
            {
                "homeBranchId": gym_branch_id,
                "documentType": "CI",
                "documentNumber": f"88{suffix[:4]}{idx:02d}",
                "fullName": f"Socio Perf {idx:02d}",
            },
            token=gym_token,
        )
        api(
            "POST",
            "/api/v1/subscriptions/manual",
            {
                "customerId": cust["id"],
                "planId": plan["id"],
                "branchId": gym_branch_id,
            },
            token=gym_token,
        )
        _, creds = api(
            "GET",
            f"/api/v1/access/credentials/customer/{cust['id']}",
            token=gym_token,
        )
        qr_token = creds[0]["credentialValue"]
        customers.append({"id": cust["id"], "qrToken": qr_token})

    os.makedirs(os.path.dirname(OUT_FILE), exist_ok=True)
    env_payload = {
        "baseUrl": BASE_URL,
        "internalBaseUrl": INTERNAL_BASE_URL,
        "platformToken": platform_token,
        "restaurant": {
            "tenantId": rest_tenant_id,
            "slug": rest_slug,
            "branchId": rest_branch_id,
            "username": rest_user,
            "password": rest_pass,
            "token": rest_token,
            "refreshToken": rest_refresh,
            "shiftId": shift["id"],
            "dishId": dishes[0]["id"],
            "dishPrice": dishes[0]["price"],
            "dishes": dishes,
        },
        "gym": {
            "tenantId": gym_tenant_id,
            "slug": gym_slug,
            "branchId": gym_branch_id,
            "username": gym_user,
            "password": gym_pass,
            "token": gym_token,
            "planId": plan["id"],
            "customers": customers,
        },
    }
    with open(OUT_FILE, "w", encoding="utf-8") as fh:
        json.dump(env_payload, fh, indent=2)
    print(f"Bootstrapped perf tenants at {OUT_FILE}: rest={rest_slug}, gym={gym_slug}")


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        print(f"ERROR bootstrap: {exc}", file=sys.stderr)
        sys.exit(1)
