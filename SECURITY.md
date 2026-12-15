# Security policy

Thank you for helping keep SkyCtrl and its users safe.

## Reporting a problem

**Please don't report security problems in a public issue.** Report them privately instead:

1. Go to the [Security tab](https://github.com/VoidedKN0X/SkyCtrl/security) of this repo.
2. Click **Report a vulnerability** and describe what you found, how to reproduce it, and which version of SkyCtrl you used.

Only the maintainer can see the report. I'll reply as soon as I can, work on a fix, and credit you in the changelog if you'd like.

## Supported versions

Only the latest release gets security fixes. Please update before reporting, and check the [changelog](CHANGELOG.md) to see whether it's already fixed.

## What counts

SkyCtrl has no server of its own and no account: it only talks to public weather services over HTTPS. So these count:

- Any way for SkyCtrl to send your places, your location or anything else to someone other than the weather services it names, or to send more than the coordinates of the place being refreshed
- Your location being read when "Current location" is off, kept more exactly than about 100 m, or read in the background
- An answer from a weather service (or someone pretending to be one) that crashes or hangs SkyCtrl in a way that could be abused, or makes it open something you didn't ask for
- Ways around the app lock, or protected screens showing up in screenshots when they shouldn't
- Another app on the phone being able to read SkyCtrl's data or make SkyCtrl do something you didn't ask for
- Weaknesses in the app lock PIN or in how your places are encrypted at rest
- Anything that lets someone run code or read files they shouldn't

## How releases are protected

Every release is built from this repo by GitHub Actions and signed with the same release key. Its SHA-256 certificate fingerprint is:

```
B9:0C:5E:78:DA:87:D0:83:1F:4A:19:6E:E4:C6:26:3D:3E:03:52:83:39:98:1F:71:64:2E:42:66:3E:40:6A:BC
```

The key never meets the build: the job that runs Gradle (and with it every plugin and library) has no secrets and produces an unsigned APK. A separate job that checks out nothing and runs no build code signs that APK, then refuses to pass it on unless it is signed by exactly this certificate and its contents are unchanged.

The [CtrlF-Droid repo](https://voidedkn0x.github.io/CtrlF-Droid/) only accepts APKs signed with this key.
