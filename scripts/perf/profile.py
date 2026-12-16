"""Windows + JDK 17. Read-only GET workload on localhost, after Measure-Startup."""
import argparse, concurrent.futures as cf, csv, ctypes as ct, hashlib, http.client
import json, math, os, re, statistics, subprocess, threading, time
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
os.chdir(ROOT)
parser = argparse.ArgumentParser()
parser.add_argument("run")
args = parser.parse_args()
if not re.fullmatch(r"[\w-]+", args.run):
    parser.error("invalid run")
out = Path("runtime/logs/perf-" + args.run)
if "idleEnd" not in (out / "times.csv").read_text(encoding="utf-8-sig"):
    raise SystemExit("Idle measurement incomplete")
rows = list(csv.DictReader((out / "samples.csv").open()))
pids = {r["service"]: int(r["pid"]) for r in rows}
if len(pids) != 9 or any(int(Path(f"runtime/pids/{n}.pid").read_text()) != p for n,p in pids.items()):
    raise SystemExit("PID mismatch")
if (out/"profile.json").exists():
    raise SystemExit("Already profiled")
kernel = ct.WinDLL("kernel32", use_last_error=True)
kernel.OpenProcess.restype = ct.c_void_p
handles = [ct.c_void_p(kernel.OpenProcess(0x1000, False, p)) for p in pids.values()]
def cpu():
    total = 0
    for h in handles:
        times = [ct.c_uint64() for _ in range(4)]
        if not h or not kernel.GetProcessTimes(h, *(ct.byref(v) for v in times)) or times[1].value:
            raise RuntimeError("process unavailable")
        total += times[2].value + times[3].value
    return total / 1e7

def pauses():
    data = []
    for n in pids:
        log = (out / f"{n}.gc").read_text()
        data += [float(x) for x in re.findall(r"Pause [^\n]*? ([0-9.]+)ms", log)]
    return len(data), sum(data)

def probe(item):
    name,pid = item
    def call(*cmd):
        return subprocess.check_output([*cmd,str(pid)],timeout=15,text=True,errors="replace")
    gc = call("jstat","-gc").splitlines()
    metrics = dict(zip(gc[0].split(),map(float,gc[1].split())))
    classes = call("jstat","-class").splitlines()[1].split()
    metrics["loaded"], metrics["unloaded"] = map(int,classes[:1]+classes[2:3])
    snap = call("jstat","-snap")
    metrics["javaThreads"] = int(re.search(r"java.threads.live=(\d+)",snap)[1])
    return name,metrics

local = threading.local()
def get(port,path):
    if not hasattr(local,"clients"):
        local.clients = {}
    c = local.clients.setdefault(port,http.client.HTTPConnection("127.0.0.1",port,timeout=5))
    try:
        c.request("GET",path)
        r = c.getresponse()
        raw = r.read()
        return r.status,json.loads(raw)
    except Exception:
        c.close()
        return 0,{}

def one(port,idx):
    path = "/api/v1/catalog/maps"
    if port == 8080 and idx % 2:
        path = "/api/v1/lineups?size=3"
    start = time.perf_counter()
    status,obj = get(port,path)
    dt = (time.perf_counter()-start)*1000
    valid = (status==200 and isinstance(obj,dict) and obj.get("code")==0 and
             isinstance(obj.get("data"),list if path.endswith("maps") else dict)
             and bool(obj["data"]))
    return dt, "ok" if valid else f"error-{status}"

def load(port,rate,seconds,workers):
    # Constant arrival rate, with a bounded outstanding queue.
    with cf.ThreadPoolExecutor(workers) as pool:
        for i in range(4):
            pool.submit(one,port,i).result()
        count0,ms0 = pauses()
        c0 = cpu()
        start = time.perf_counter()
        tasks = []
        for i in range(rate*seconds):
            time.sleep(max(0,start + i/rate - time.perf_counter()))
            if i >= workers*2 and not tasks[i-workers*2].done():
                raise RuntimeError("backlog, stopping workload")
            tasks.append(pool.submit(one,port,i))
        results = [t.result() for t in tasks]
        time.sleep(max(0,start+seconds-time.perf_counter()))
        elapsed = time.perf_counter()-start
        used = cpu()-c0
        count1,ms1 = pauses()
    with (out/f"latency-{port}.csv").open("w",newline="") as f:
        w = csv.writer(f)
        w.writerow(["ms","status"])
        w.writerows(results)
    statuses = Counter(s for _,s in results)
    lats = sorted(ms for ms,s in results if s=="ok")
    pct = lambda q: lats[math.ceil(q*len(lats))-1] if lats else None
    return dict(port=port,seconds=elapsed,status=statuses,ok_rps=len(lats)/elapsed,
                p95=pct(.95),p99=pct(.99),cpu_s=used,gc_count=count1-count0,gc_ms=ms1-ms0)

def contracts():
    docs = {}
    for name in pids:
        if name=="gateway":
            continue
        status,spec = get(8080,"/api-docs/"+name)
        if status != 200 or not spec.get("paths"):
            docs[name] = dict(error=status)
            continue
        canonical = json.dumps(spec,sort_keys=True,separators=(",",":")).encode()
        docs[name] = dict(paths=len(spec["paths"]),sha256=hashlib.sha256(canonical).hexdigest())
    return docs

cpu()
with cf.ThreadPoolExecutor(3) as pool:
    jvm = dict(pool.map(probe,pids.items()))
(out/"jvm.json").write_text(json.dumps(jvm,indent=2))
print("JVM snapshots collected",flush=True)
result = {"gateway":load(8080,1,30,1),"catalog":load(8083,40,30,4)}
result["openapi"] = contracts()
for name,pid in pids.items():
    # Attach only after load. Avoid changing the measured startup/idle footprint.
    cache = subprocess.check_output(["jcmd",str(pid),"Compiler.codecache"],timeout=15,text=True)
    (out/f"{name}.codecache").write_text(cache)
(out/"profile.json").write_text(json.dumps(result,indent=2))
print(result,flush=True)
