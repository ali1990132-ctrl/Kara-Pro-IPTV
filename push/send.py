"""Send new panel notifications from config.json to the FCM topic 'all'."""
import json, os, subprocess, sys


def load(text):
    try:
        return json.loads(text)
    except ValueError:
        return {}


def pending(new, old):
    out = []
    p = new.get("push") or {}
    if p.get("id") and p.get("id") != (old.get("push") or {}).get("id"):
        # The app itself shows the push only if the user matches the audience.
        out.append(("push", p["id"], p.get("t", ""), p.get("x", ""), p.get("aud", "all"),
                    {k: str(p[k]) for k in ("open", "img") if p.get(k)}))
    seen = {m.get("id") for m in old.get("messages") or []}
    for m in new.get("messages") or []:
        if m.get("push") and m.get("id") not in seen:
            out.append(("message", m["id"], m.get("title", ""), m.get("text", ""), "all"))
    return out


def message(kind, i, t, x, aud, extra=None):
    return {"message": {"topic": "all", "android": {"priority": "HIGH"},
                        "data": {"kind": kind, "id": str(i), "t": t, "x": x, "aud": aud, **(extra or {})}}}


def main():
    new = load(open("config.json", encoding="utf-8").read())
    prev = subprocess.run(["git", "show", os.environ.get("BEFORE", "HEAD~1") + ":config.json"],
                          capture_output=True, text=True)
    if prev.returncode:
        sys.exit("previous config.json not found, nothing sent")
    items = pending(new, load(prev.stdout))
    if not items:
        print("nothing new")
        return
    if not os.environ.get("FCM_SERVICE_ACCOUNT"):
        print("::warning::FCM_SERVICE_ACCOUNT secret is not set, nothing sent")
        return
    from google.oauth2 import service_account
    from google.auth.transport.requests import AuthorizedSession
    info = json.loads(os.environ["FCM_SERVICE_ACCOUNT"])
    s = AuthorizedSession(service_account.Credentials.from_service_account_info(
        info, scopes=["https://www.googleapis.com/auth/firebase.messaging"]))
    url = f"https://fcm.googleapis.com/v1/projects/{info['project_id']}/messages:send"
    for it in items:
        r = s.post(url, json=message(*it), timeout=30)
        print(it[0], it[1], r.status_code)
        r.raise_for_status()


if __name__ == "__main__":
    main()
