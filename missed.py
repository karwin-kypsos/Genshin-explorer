"""Run with python missed.py route.json trail-progress.csv"""
import csv, json, sys
from pathlib import Path

route_file, ledger = map(Path, sys.argv[1:])
route = json.loads(route_file.read_text(encoding='utf8'))
folder = Path(str(route_file.resolve())+'.trail')
logfile = folder/'progress.json'
log = json.loads(logfile.read_text(encoding='utf8')) if logfile.exists() else {}
if log and log.get('routeID') != route.get('routeID'):
    raise ValueError('Wrong run log')
with ledger.open(encoding='utf-8-sig', newline='') as src:
    rows = list(csv.reader(src))
header = next(i for i,row in enumerate(rows) if row[:2]==['Chest','Status'])
meta = dict(row for row in rows[:header] if len(row)==2)
entries = rows[header+1:]
if str(route.get('routeID','')).startswith('youtube:'):
    if meta.get('Route')!=route['routeID'].split(':',1)[1]+'.mp4':
        raise ValueError('Use the CSV from the same YouTube guide')
recorded = set()
out = []
for chest,status,actual,expected,t,updated in entries:
    if t:
        recorded.add(float(t))
    if status=='pending':
        out.append([chest,t,'Pending chest',expected])
    elif status=='opened' and not actual:
        out.append([chest,t,'Opened, payout unknown',''])
attempted = set(log.get('attempts',[]))
for t in sorted({s['videoTime'] for s in route['steps'] if s.get('kind')=='Prompt'}-recorded):
    out.append(['',t,'Pickup unconfirmed' if t in attempted else 'Guide prompt to review',''])
if meta.get('Total chests'):
    unknown = int(meta['Total chests'])-len(entries)
    if unknown>0:
        out.append(['','',str(unknown)+' chests without IDs in ledger',''])
folder.mkdir(exist_ok=True)
with (folder/'missed.csv').open('w', encoding='utf-8-sig', newline='') as dst:
    writer=csv.writer(dst)
    writer.writerow(['Chest ID','Video seconds','Reason','Expected Primogems'])
    writer.writerows(out)
print('Saved',folder/'missed.csv')
print('Remaining chests',meta.get('Left') or 'unknown')
print('Estimated remaining Primogems',meta.get('Estimated left') or 'unknown')