# JaaS classroom setup

E-Tutor issues a room-specific RS256 token to each booked participant during the lesson. The tutor receives moderator permissions. The signing key stays on the backend. JaaS hosts the media, so a locally running E-Tutor app needs outbound internet access and browser camera and microphone permissions.

1. In the 8x8 JaaS console, open **API Keys** for the intended application. Generate a key pair or upload the public part of your own RSA key pair. Keep the private key on your machine. [JaaS API keys](https://developer.8x8.com/jaas/docs/jaas-console-api-keys/)
2. Set `JAAS_APP_ID` to the console App ID and `JAAS_KEY_ID` to the full Key ID, including its App ID prefix. In the backend's ignored `.env`, set `JAAS_PRIVATE_KEY_BASE64` to the single-line Base64 encoding of the unencrypted PKCS#8 DER private key. Leave the existing environment entries in place.
3. With OpenSSL available, convert the PEM to the required form locally. The following PowerShell snippet copies the value to your clipboard without printing it. Paste it into the ignored backend file and clear the clipboard.

   ```powershell
   $etutorJaasDer = Join-Path $env:TEMP ("etutor-jaas-" + [guid]::NewGuid() + ".der")
   try {
     openssl pkcs8 -topk8 -nocrypt -in .\jaasauth.key -outform DER -out $etutorJaasDer
     if ($LASTEXITCODE -ne 0) { throw "JaaS key conversion failed" }
     Set-Clipboard -Value ([Convert]::ToBase64String([IO.File]::ReadAllBytes($etutorJaasDer)))
   } finally {
     if (Test-Path -LiteralPath $etutorJaasDer) { Remove-Item -LiteralPath $etutorJaasDer }
   }
   ```

4. Restart the backend. At the start of a confirmed lesson, sign in as its student and tutor in separate browser profiles. Open **Join classroom** from each dashboard, choose **Join video**, and use the JaaS pre-join controls. Verify both participants can see and hear each other, the tutor controls are available, the student can leave and reconnect during the lesson, and the classroom is closed at the scheduled end.

An eligible join returns HTTP 503 when the provider settings are missing or invalid. The app closes its embedded conference at the end of the booking and the backend stops issuing tokens. Token expiry controls new admission and the application closes its own embed. Provider-side teardown of an already connected client is a separate capability. [JaaS JWT claims](https://developer.8x8.com/jaas/docs/api-keys-jwt/) · [JaaS iframe integration](https://developer.8x8.com/jaas/docs/iframe-api-integration/)
