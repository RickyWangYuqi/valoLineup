"""Recompute aligned process totals, phase timings and pause statistics from local runs."""
from collections import defaultdict
from pathlib import Path
from statistics import median
from datetime import datetime
import csv, json, re, sys

BASE = Path(__file__).resolve().parents[2]/"runtime/logs"

def read_csv(path):
    with path.open(encoding="utf-8-sig") as f:
        return list(csv.DictReader(f))

def stamp(s):
    t = datetime.strptime(s[:12],"%H:%M:%S.%f")
    return t.hour*3600+t.minute*60+t.second+t.microsecond/1e6

def phase(log):
    def line(pattern):
        return next(s for s in log.splitlines() if re.search(pattern,s))
    start = stamp(line(r"Starting \w+Application "))
    http = stamp(line(r"(Tomcat|Netty) started on port"))
    reg = stamp(line("register finished"))
    finish = line(r"Started \w+Application in ")
    spring,uptime = map(float,re.search(r"in ([\d.]+) seconds \(process running for ([\d.]+)",finish).groups())
    scan = re.search(r"scanning in (\d+) ms. Found (\d+) Redis",log)
    context = re.search(r"initialization completed in (\d+) ms",log)
    return dict(spring=spring,uptime=uptime,preSpring=round(uptime-spring,3),
                startingToPort=round((http-start)%86400,3),portToReg=round((reg-http)%86400,3),
                regToStarted=round((stamp(finish)-reg)%86400,3),
                contextMs=int(context[1]) if context else None,
                dnsWarnings=log.count("Cannot determine local hostname"),
                scanMs=int(scan[1]) if scan else None,repoCount=int(scan[2]) if scan else None)

def summarize(run):
    if not re.fullmatch(r"[\w-]+",run):
        raise ValueError("run name")
    d=BASE/("perf-"+run)
    times={(r["service"],r["event"]):int(r["ms"]) for r in read_csv(d/"times.csv")}
    ready=times["all","ready"]
    last=times["all","idleEnd"]
    rows=read_csv(d/"samples.csv")
    stages=defaultdict(dict)
    for row in rows:
        ms=int(row["ms"])
        if row["service"] in stages[ms]:
            raise ValueError("ambiguous timestamp")
        stages[ms][row["service"]]=row
    idle=[g for t,g in stages.items() if t>=last-30000]
    assert idle and all(len(g)==9 for g in idle)
    def total(g,k): return sum(int(r[k]) for r in g.values())
    summary={"ready_s":ready/1000,"listen_s":times["gateway","listen"]/1000,
             "cpuStartup_s":total(stages[max(t for t in stages if t<=ready)],"cpu100ns")/1e7}
    for k in ("ws","private"):
        summary["peak_"+k]=max(total(g,k) for t,g in stages.items() if t<=ready)/2**20
        values=[total(g,k)/2**20 for g in idle]
        summary["idle_"+k]=median(values)
        summary["range_"+k]=[min(values),max(values)]
    summary["threads"]=median(total(g,"threads") for g in idle)
    jvm=json.loads((d/"jvm.json").read_text())
    services={}
    pauses=[]
    for n,j in jvm.items():
        p=phase((d/f"{n}.log").read_text(encoding="utf-8",errors="replace"))
        p["listen_s"]=(times[n,"listen"]-times[n,"launch"])/1000
        p["ws"]=median(int(g[n]["ws"]) for g in idle)/2**20
        p["private"]=median(int(g[n]["private"]) for g in idle)/2**20
        p["heap"]=sum(j[k] for k in ("S0U","S1U","EU","OU"))/1024
        p["heapCommitted"]=sum(j[k] for k in ("S0C","S1C","EC","OC"))/1024
        p["meta"]=j["MU"]/1024
        cache=d/f"{n}.codecache"
        if cache.exists():
            p["codeAfterLoad"]=sum(map(int,re.findall(r"\bused=(\d+)Kb",cache.read_text())))/1024
        for k in ("loaded","unloaded","javaThreads","YGC","FGC","CGC"):
            p[k]=int(j[k])
        gc=(d/f"{n}.gc").read_text()
        events=re.findall(r"\[([\d.]+)s\].*?Pause [^\n]*? ([\d.]+)ms",gc)
        sampled=[float(ms) for s,ms in events if float(s)*1000<=ready-times[n,"launch"]]
        p["pauses"]=len(sampled)
        p["pause_ms"]=sum(sampled)
        pauses.extend(sampled)
        services[n]=p
    summary["maxPauseMs"]=max(pauses,default=None)
    for k in ("heap","heapCommitted","meta","loaded","unloaded","javaThreads","YGC","FGC","CGC",
              "pauses","pause_ms","dnsWarnings","scanMs","codeAfterLoad","spring"):
        if all(p.get(k) is not None for p in services.values()):
            summary[k]=sum(p[k] for p in services.values())
    record={"run":run,"summary":summary,"services":services}
    if (d/"profile.json").exists():
        record["load"]=json.loads((d/"profile.json").read_text())
    (d/"summary.json").write_text(json.dumps(record,indent=2))
    return record

if __name__=="__main__":
    reference=None
    for run in sys.argv[1:]:
        row=summarize(run)
        print(run,row["summary"])
        if "load" not in row:
            continue
        docs=row["load"]["openapi"]
        assert len(docs)==8 and all(v.get("paths") for v in docs.values()),"OpenAPI missing"
        hashes=read_csv(BASE/("perf-"+run)/"jars.csv")
        if reference is None:
            reference=hashes,docs
        print("Same JARs:",hashes==reference[0],"same OpenAPI:",docs==reference[1])
        print(row["load"]["gateway"],row["load"]["catalog"])
