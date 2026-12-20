import os

os.environ.setdefault(
    "DATABASE_URL",
    "postgresql+psycopg://postgres:root@127.0.0.1:5432/ytfamily_test",
)
os.environ.setdefault("SECRET_KEY", "test-secret")

from app.repositories.child_repo import ChildRepository
from app.repositories.family_repo import FamilyRepository
from app.web.child_routes import CHILD_COOKIE, FAMILY_COOKIE
from tests.conftest import api_client, create_test_child, reset_test_db


def setup_module():
    reset_test_db()


def test_leave_returns_to_profile_picker():
    db, child, _token = create_test_child(limit=30, family_code="LEAVE1")
    family = FamilyRepository(db).get_by_id(child.family_id)
    ChildRepository(db).create(family.id, "OtherKid", 30, "#222")
    code = family.code
    child_id = child.id
    db.close()

    with api_client() as client:
        joined = client.post("/watch/join", data={"family_code": code})
        assert joined.status_code == 200
        selected = client.post(
            "/watch/select",
            data={"child_id": child_id},
            follow_redirects=False,
        )
        assert selected.status_code == 303
        left = client.post("/watch/leave", follow_redirects=True)
        assert left.status_code == 200
        assert "TestChild" in left.text
        assert "OtherKid" in left.text
        assert client.cookies.get(CHILD_COOKIE) is None
        assert client.cookies.get(FAMILY_COOKIE) == code
