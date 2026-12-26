from app.main import app


def test_health_endpoint_is_registered() -> None:
    assert "/health" in {route.path for route in app.routes}
