---
name: Bug report
about: Create a report to help us improve
title: "[BUG] Your bug title"
labels: ''
assignees: ''

---

**Describe the bug**
A clear and concise description of what the bug is.

**To Reproduce**
Steps to reproduce the behavior:
1. Go to '...'
2. Click on '....'
3. Scroll down to '....'
4. See error

**Expected behavior**
A clear and concise description of what you expected to happen.

**Screenshots**
If applicable, add screenshots to help explain your problem.

**Smartphone (please complete the following information):**
 - Device: [e.g. Qin F22 Pro]
 - OS: [e.g. Android 14]

**Logs**
This is not required, but if you know how to use adb and have USB debugging enabled, please provide logs through the following steps:

1. Start tracking logs through the following commands:

LINUX/MACOS
`adb logcat -c && adb logcat | grep com.ellisjfrank.slippod > slippod-log.txt`

If you're on windows you can try running that command through git bash, otherwise if anyone can convert that to a CMD command, please let me know
2. Recreate the bug.
3. Once the bug has happened, press CTRL+C to stop the logging, and upload the file as part of your issue.

If you don't know what any of this means, you can skip this part of the issue template, but providing logs will make it much easier for me to fix your issue.

**Additional context**
Add any other context about the problem here.
