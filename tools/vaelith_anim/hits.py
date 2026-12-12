import sys; sys.path.insert(0,'.')
import importlib, build_clips as b
from solve import solve
from rig import head_hits
for name,n,params,_ in b.LIST:
    bad=[t for t in range(n+1) if head_hits(*solve(params(t))[:2])]
    print(name,len(bad),bad)
