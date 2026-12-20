# Android localhost Node.js server

The Android app's planned local service endpoint is:

- Base URL: `http://127.0.0.1:5000`
- Health: `GET /health`
- Status: `GET /api/status`

The companion Node.js server is in [server.js](server.js). It binds only to
loopback, so it is reachable by the app on the same tablet and is not a public
or LAN server.

## Important runtime requirement

The Android project is currently a native Kotlin app and does not include a
Node.js runtime. Adding `server.js` to the repository does not make it run
inside Android by itself. The app still needs an Android-compatible embedded
Node.js runtime and lifecycle integration (start on app launch, stop on app
shutdown). That integration has not yet been added or build-verified.

## Media path and bandwidth

The localhost API is for app control/status. It does not itself receive
satellite RF or reduce internet traffic. The intended media path is:

1. Obtain an authorized live QO-100 MPEG-TS/audio-video input.
2. Process/transcode it on the tablet only if a compatible Android media
   pipeline and sufficient CPU are available.
3. Play the resulting local stream through the app.

If the tablet fetches a high-bitrate remote stream and transcodes it locally,
the incoming internet usage remains high. A 24 kbit/s output rate only limits
the outgoing/local encoded stream; it does not retroactively reduce the
downloaded source bitrate. A local server cannot create satellite reception
without an RF front-end.

## Current status

This is a minimal local control API scaffold. It reports
`liveInputConnected: false` and `transcoding: false` intentionally. No
live input, media relay, or 24 kbit/s end-to-end stream is claimed.
