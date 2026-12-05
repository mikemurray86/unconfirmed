#!/usr/bin/env -S uv run --script
# /// script
# requires-python = ">=3.11"
# dependencies = ["requests>=2.32"]
# ///
"""
Uploads a release APK to the Amazon Appstore through the App Submission API, and sets the
listing's "Recent changes" to the release notes. Run it through `just publish-amazon`, which builds
the APK and checks the changelog first.

Amazon keeps every change in one open "edit" per app, the same one the developer console shows as
the upcoming version. This script reuses that edit when there is one, otherwise opens it. Then it:

    1. Replaces the edit's APK with the new one (or uploads it, if the edit has none).
    2. Sets "Recent changes" in the en-US listing.
    3. With --submit only: commits the edit, which sends it to Amazon's review.

Without --submit, open the developer console to look the version over and press Submit yourself.

Signs in with a Login with Amazon security profile's client ID and secret, read from the
AMAZON_CLIENT_ID and AMAZON_CLIENT_SECRET environment variables. See README.md.
"""

import argparse
import os
import sys
from pathlib import Path

import requests

TOKEN_URL = "https://api.amazon.com/auth/o2/token"
API = "https://developer.amazon.com/api/appstore/v1/applications"


def check(response: requests.Response, step: str) -> requests.Response:
    if not response.ok:
        sys.exit(f"Amazon refused to {step} ({response.status_code}): {response.text}")
    return response


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--app-id", required=True, help="The app's ID from the developer console, amzn1.devportal.mobileapp.…")
    parser.add_argument("--apk", required=True, type=Path)
    parser.add_argument("--notes", required=True, help="en-US recent changes")
    parser.add_argument("--submit", action="store_true", help="Commit the edit, sending it to Amazon's review")
    args = parser.parse_args()

    client_id = os.environ.get("AMAZON_CLIENT_ID")
    client_secret = os.environ.get("AMAZON_CLIENT_SECRET")
    if not client_id or not client_secret:
        sys.exit("AMAZON_CLIENT_ID and AMAZON_CLIENT_SECRET must be set. See README.md")

    token = check(
        requests.post(
            TOKEN_URL,
            data={
                "grant_type": "client_credentials",
                "client_id": client_id,
                "client_secret": client_secret,
                "scope": "appstore::apps:readwrite",
            },
        ),
        "sign in",
    ).json()["access_token"]
    session = requests.Session()
    session.headers["Authorization"] = f"Bearer {token}"

    app = f"{API}/{args.app_id}"
    active = check(session.get(f"{app}/edits"), "list the open edit")
    edit = active.json().get("id") if active.content else None
    if edit:
        print(f"Reusing the open edit {edit}")
    else:
        edit = check(session.post(f"{app}/edits"), "open an edit").json()["id"]
        print(f"Opened edit {edit}")
    edits = f"{app}/edits/{edit}"

    apks = check(session.get(f"{edits}/apks"), "list the edit's APKs").json()
    if len(apks) > 1:
        sys.exit(
            f"The edit has {len(apks)} APKs, and this script only handles one. "
            "Remove the extra ones in the developer console first"
        )

    print(f"Uploading {args.apk} ...")
    with args.apk.open("rb") as apk:
        headers = {"Content-Type": "application/octet-stream"}
        if apks:
            apk_id = apks[0]["id"]
            etag = check(session.get(f"{edits}/apks/{apk_id}"), "look up the current APK").headers["ETag"]
            check(
                session.put(f"{edits}/apks/{apk_id}/replace", headers={**headers, "If-Match": etag}, data=apk, timeout=600),
                "replace the APK",
            )
        else:
            check(session.post(f"{edits}/apks/upload", headers=headers, data=apk, timeout=600), "take the APK")
    print("Uploaded the APK")

    listing = check(session.get(f"{edits}/listings/en-US"), "read the en-US listing")
    body = listing.json()
    body["recentChanges"] = args.notes
    check(
        session.put(f"{edits}/listings/en-US", headers={"If-Match": listing.headers["ETag"]}, json=body),
        "update the en-US listing's recent changes",
    )
    print("Set Recent changes")

    if not args.submit:
        print("Left the edit open. Look it over in the Amazon developer console and press Submit")
        return

    etag = check(session.get(edits), "look up the edit").headers["ETag"]
    check(session.post(f"{edits}/commit", headers={"If-Match": etag}), "submit the edit")
    print("Submitted to Amazon's review")


if __name__ == "__main__":
    main()
