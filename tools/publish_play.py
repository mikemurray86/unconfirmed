#!/usr/bin/env -S uv run --script
# /// script
# requires-python = ">=3.11"
# dependencies = ["google-auth>=2.30", "requests>=2.32"]
# ///
"""
Uploads a release bundle to Google Play through the Play Developer API, and puts it on a track
with release notes. Run it through `just publish-play`, which builds the bundle and checks the
changelog first.

Steps, all inside one "edit" that Play applies only at the end:

    1. Open an edit.
    2. Upload the .aab.
    3. Upload R8's mapping.txt, so Play Console shows readable crash stack traces.
    4. Point the track at the new versionCode, with the notes for en-US.
    5. Commit the edit. Nothing changes in Play Console until this succeeds.

Signs in as a Google Cloud service account whose JSON key file is given with --credentials. See
README.md for setting that account up.
"""

import argparse
import sys
from pathlib import Path

import requests
from google.auth.transport.requests import AuthorizedSession
from google.oauth2 import service_account

API = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications"
UPLOAD_API = "https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications"
SCOPE = "https://www.googleapis.com/auth/androidpublisher"


def check(response: requests.Response, step: str) -> dict:
    if not response.ok:
        try:
            message = response.json()["error"]["message"]
        except (ValueError, KeyError, TypeError):
            message = response.text
        sys.exit(f"Google Play refused to {step} ({response.status_code}): {message}")
    return response.json() if response.content else {}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--package", required=True)
    parser.add_argument("--bundle", required=True, type=Path)
    parser.add_argument("--mapping", type=Path, help="R8's mapping.txt. Skipped when missing")
    parser.add_argument("--credentials", required=True, type=Path, help="The service account's JSON key")
    parser.add_argument("--track", default="internal", help="internal, alpha, beta, production, or a custom track")
    parser.add_argument("--version-name", required=True)
    parser.add_argument("--notes", required=True, help="en-US release notes, 500 characters at most")
    parser.add_argument("--draft", action="store_true", help="Leave the release as a draft to roll out by hand")
    args = parser.parse_args()

    if not args.credentials.is_file():
        sys.exit(f"{args.credentials} is missing. See README.md for making the Play service account")
    credentials = service_account.Credentials.from_service_account_file(str(args.credentials), scopes=[SCOPE])
    session = AuthorizedSession(credentials)

    edit = check(session.post(f"{API}/{args.package}/edits", json={}), "open an edit")["id"]
    edits = f"{API}/{args.package}/edits/{edit}"
    upload_edits = f"{UPLOAD_API}/{args.package}/edits/{edit}"

    print(f"Uploading {args.bundle} ...")
    with args.bundle.open("rb") as bundle:
        uploaded = check(
            session.post(
                f"{upload_edits}/bundles",
                params={"uploadType": "media"},
                headers={"Content-Type": "application/octet-stream"},
                data=bundle,
                timeout=600,
            ),
            "take the bundle",
        )
    version_code = uploaded["versionCode"]
    print(f"Uploaded versionCode {version_code}")

    if args.mapping and args.mapping.is_file():
        with args.mapping.open("rb") as mapping:
            check(
                session.post(
                    f"{upload_edits}/apks/{version_code}/deobfuscationFiles/proguard",
                    params={"uploadType": "media"},
                    headers={"Content-Type": "application/octet-stream"},
                    data=mapping,
                    timeout=600,
                ),
                "take the R8 mapping file",
            )
        print("Uploaded the R8 mapping file")

    status = "draft" if args.draft else "completed"
    check(
        session.put(
            f"{edits}/tracks/{args.track}",
            json={
                "track": args.track,
                "releases": [
                    {
                        "name": args.version_name,
                        "versionCodes": [str(version_code)],
                        "status": status,
                        "releaseNotes": [{"language": "en-US", "text": args.notes}],
                    }
                ],
            },
        ),
        f"put the release on the {args.track} track",
    )

    check(session.post(f"{edits}:commit"), "commit the edit")
    print(f"{args.version_name} ({version_code}) is on the {args.track} track as {status}")


if __name__ == "__main__":
    main()
