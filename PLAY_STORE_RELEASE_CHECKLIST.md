# O Player — Play Store release readiness

This repository currently builds a **debug APK**. A successful debug build is not a Play Store release.

## Implemented in Phase 10
- On-device theme selection and saved theme preference.
- Premium theme unlock is granted only from Google's rewarded-ad reward callback.
- Google demo rewarded-ad unit is used for development/testing only.
- Ads are opt-in from the Theme Store; there are no forced interstitials.
- Ad request configuration limits content rating and marks the request as under-age-of-consent.

## Required before production release
- Register O Player in the publisher's AdMob account and replace the sample AdMob App ID and rewarded ad-unit ID.
- Add and verify a Google User Messaging Platform (UMP) consent flow for regions where consent is required; do not initialize/request production ads before required consent handling.
- Review AdMob and Google Play policies for the app's actual audience, content rating, privacy disclosures and ad placement.
- Publish a public privacy policy that accurately explains media permissions, diagnostics, advertising identifiers and any data collection. Do not claim "no data collected" without reviewing SDK behavior and the final Data safety form.
- Complete Google Play Console app details, screenshots, icon, contact details, content rating questionnaire and Data safety form.
- Build and sign a release AAB with a securely stored upload key; never commit signing keys or passwords.
- Verify target API requirements and Play Console warnings at submission time.
- Test on physical Android devices, including Android 8 through current supported versions, media permissions, biometric availability, ads unavailable/offline, and theme persistence.
- Confirm package name, version code, version name, app access instructions and release notes.

## Honest status
- Play Store publication: **Not submitted**.
- Production AdMob account and IDs: **Not configured**.
- Public privacy policy and UMP consent flow: **Not configured**.
- Release signing: **Not configured**.
- This project must not be advertised as production-ready until every required item above is completed and reviewed.
