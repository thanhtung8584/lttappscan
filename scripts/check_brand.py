from pathlib import Path
import hashlib
root=Path(__file__).resolve().parents[1]
expected='95cb7d5d529b0287b208b8fa9f4562a2dda312e6fb041b7168b2cf290607b54c'
actual=hashlib.sha256((root/'assets/logo.png').read_bytes()).hexdigest()
if actual != expected:
    raise SystemExit('FAIL BRAND-001: logo changed')
print('PASS BRAND-001: original approved logo')
