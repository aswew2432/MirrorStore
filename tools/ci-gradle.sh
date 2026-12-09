#!/usr/bin/env bash
# Keep compiler/Gradle diagnostics visible in GitHub's check annotations as well as the job log.
set -euo pipefail
log=$(mktemp)
trap 'rm -f "$log"' EXIT
if ./gradlew --no-daemon "$@" 2>&1 | tee "$log"; then
    exit 0
fi
python3 - "$log" <<'PY'
from pathlib import Path
import re
import sys

log = Path(sys.argv[1]).read_text(errors='replace')
log = re.sub(r'\x1b\[[0-9;]*[a-zA-Z]', '', log)
compiler = [line for line in log.splitlines() if line.startswith(('e: ', 'error: ', 'ERROR: '))]
reason = '\n'.join(compiler[:10])
if not reason:
    reason = log.partition('* What went wrong:')[2].partition('* Try:')[0].strip()
if not reason:
    reason = '\n'.join(log.splitlines()[-12:])
reason = reason[:3000].replace('%', '%25').replace('\r', '%0D').replace('\n', '%0A')
print(f'::error title=Gradle build failed::{reason}')
PY
exit 1
