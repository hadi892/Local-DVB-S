# Free relay host deployment plan (OCI Always Free candidate)

This document prepares the next deployment stage. It does not create an Oracle account, provision a VM, or claim that a relay is running.

## Candidate host

Oracle Cloud Infrastructure (OCI) Always Free Ampere A1 is the first candidate to evaluate:

- Up to 2 OCPUs and 12 GB RAM equivalent for Always Free A1 compute.
- Up to 10 TB/month outbound transfer under the published Always Free allowance.
- Always Free compute is provisioned in the tenancy's home region.
- Capacity may be unavailable in the selected region.
- Idle Always Free instances can be reclaimed under Oracle's published utilization criteria.
- Account registration commonly requires a phone number and payment card. Do not proceed if the user does not accept those requirements.

Official current terms:
https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm
https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier.htm

## Intended data path

QO-100 public SRT candidate -> remote OCI VM -> FFmpeg transcode -> authenticated SRT output -> Android player.

The input-to-VM leg carries the original source bitrate. The 24 kbit/s profile only applies after FFmpeg transcodes the stream. It does not reduce traffic on the input-to-VM leg.

## Planned VM and software

- Ubuntu ARM64 image explicitly marked Always Free eligible.
- OCI Ampere A1, initially 1 OCPU and 6 GB RAM; increase only within the documented free limits if needed.
- FFmpeg build with SRT protocol support.
- One supervised FFmpeg process, with restart-on-failure and bounded logs.
- Firewall: expose only the required SRT output port; do not expose SSH to the whole internet if avoidable.
- SRT output protected by a strong passphrase or a private network tunnel. Never commit secrets to GitHub.

## Required validation before calling it operational

1. Confirm account has Always Free A1 capacity in its home region.
2. Confirm VM shape, image, boot volume, public network and estimated charges are all marked Always Free before creation.
3. Confirm QO-100 SRT candidate is reachable and its operator permits the intended use and re-encoding.
4. Confirm MPEG-TS payload and presence of both audio and video.
5. Measure source bitrate, CPU load, dropped frames, output bitrate and actual network wire rate.
6. Verify output from the Android player.
7. Monitor monthly egress and configure budget/usage alerts. The 24 kbit/s target is not a guaranteed wire-rate cap.

## Current status

No OCI tenancy or VM is connected to this repository. No server has been provisioned and no live stream is running. This plan is a deployment blueprint only.
