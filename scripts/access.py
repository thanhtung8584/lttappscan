import os, hashlib, secrets, base64, json, pathlib
p=os.environ['LTT_PASSWORD']; assert len(p)>=16, 'Password must have at least 16 characters'
salt=secrets.token_bytes(24)
b64=lambda b:base64.b64encode(b).decode()
pathlib.Path('control').mkdir(exist_ok=True)
pathlib.Path('control/access.json').write_text(json.dumps(dict(enabled=True,revision=secrets.token_hex(16),iterations=600000,salt=b64(salt),hash=b64(hashlib.pbkdf2_hmac('sha256',p.encode(),salt,600000))),indent=2)+'\n')
