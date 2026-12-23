#!/usr/bin/env -S uv run --script
# /// script
# requires-python = ">=3.11"
# dependencies = ["google-auth>=2.30", "requests>=2.32"]
# ///
"""
Downloads the universal APK Google Play made from an uploaded bundle. Play signs it with the same key
as the copies it gives players, so either can update the other without losing progress. Run it through
`just play-apk`. It only reads from Play, and the bundle must already be uploaded.

Signs in with the service account key given with --credentials, as publish_play.py does.
"""

import argparse
import sys
from pathlib import Path

import requests
from google.auth.transport.requests import AuthorizedSession
from google.oauth2 import service_account

API = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications"
SCOPE = "https://www.googleapis.com/auth/androidpublisher"


def check(response: requests.Response, step: str) -> requests.Response:
    if not response.ok:
        try:
            message = response.json()["error"]["message"]
        except (ValueError, KeyError, TypeError):
            message = response.text
        sys.exit(f"Google Play refused to {step} ({response.status_code}): {message}")
    return response


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--package", required=True)
    parser.add_argument("--version-code", required=True, type=int)
    parser.add_argument("--credentials", required=True, type=Path, help="The service account's JSON key")
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()

    if not args.credentials.is_file():
        sys.exit(f"{args.credentials} is missing. See README.md for making the Play service account")
    credentials = service_account.Credentials.from_service_account_file(str(args.credentials), scopes=[SCOPE])
    session = AuthorizedSession(credentials)

    generated = f"{API}/{args.package}/generatedApks/{args.version_code}"
    response = session.get(generated, timeout=60)
    if response.status_code == 404:
        sys.exit(f"Google Play has no versionCode {args.version_code}. Upload it first with just publish-play")
    keys = check(response, "list its APKs").json().get("generatedApks", [])

    # One entry per signing key. There's more than one only after a key upgrade in Play Console, and
    # then the right choice depends on which key existing players have, so don't guess.
    universal = [key for key in keys if "generatedUniversalApk" in key]
    if not universal:
        sys.exit(f"Google Play has no universal APK for versionCode {args.version_code} yet. Try again in a few minutes")
    if len(universal) > 1:
        sys.exit("Google Play has APKs signed with more than one key, and this script can't tell which to use")

    download = universal[0]["generatedUniversalApk"]["downloadId"]
    with check(
        session.get(f"{generated}/downloads/{download}:download", params={"alt": "media"}, stream=True, timeout=600),
        "send the APK",
    ) as apk:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        with args.output.open("wb") as file:
            for chunk in apk.iter_content(1 << 20):
                file.write(chunk)
    print(f"Saved {args.output}, signed with the key whose SHA-256 is {universal[0]['certificateSha256Hash']}")


if __name__ == "__main__":
    main()
