from pathlib import Path
import sys
root=Path(__file__).resolve().parents[1]
prod=root/'data/binance/src/main'
violations=[]
text='\n'.join(p.read_text(errors='ignore') for p in prod.rglob('*.kt'))
required=['https://data-api.binance.vision','wss://data-stream.binance.vision:443']
for token in required:
    if token not in text: violations.append(f'missing market-data-only endpoint {token}')
for token in ['X-MBX-APIKEY','/api/v3/order','listenKey','secretKey','createOrder','api.binance.com','stream.binance.com:9443']:
    if token in text: violations.append(f'forbidden authenticated/broader transport token: {token}')
if violations:
    print('Public transport boundary violations:', *violations, sep='\n - '); sys.exit(1)
print('Public transport boundary PASS: market-data-only hosts, no authenticated trading/user-data surface')
