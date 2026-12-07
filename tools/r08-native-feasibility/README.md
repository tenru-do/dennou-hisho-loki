# R08 native feasibility core

Offline protocol and connection-lifecycle prototypes; not wired into the Android application. No Bluetooth API calls or device writes.

R08Protocol describes the published 16-byte command envelope. R08Session models generation-token rejection, explicit QRing pause/resume, setup timeouts, input gating and bounded reconnect delays. The session model does not itself schedule retries, connect, configure or identify a ring.

Use JDK javac to compile the four Java files into a separate build directory, then run R08ProtocolChecks and R08SessionChecks. The 27 protocol and 35 lifecycle assertions are not hardware validation.

Protocol reference: https://github.com/Anezium/R08-Access-Bridge/blob/main/plans/001-qring-ring-battery-and-sleep.md . Code was independently written from the documented protocol facts; upstream implementation was not copied.
