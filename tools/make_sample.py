"""Fill a copy of the v7.2 template with deterministic sample data (inputs only).
usage: python3 -I make_sample.py TEMPLATE OUT CTYPE [basis]
"""
import sys, random, datetime as dt, warnings
warnings.filterwarnings('ignore')
import openpyxl
from openpyxl.utils import get_column_letter as L

tpl, out, ctype = sys.argv[1], sys.argv[2], sys.argv[3]
basis = sys.argv[4] if len(sys.argv) > 4 else 'To date'
opts = set(sys.argv[5:])
rnd = random.Random(hash(ctype + basis) & 0xffff)
wb = openpyxl.load_workbook(tpl)
S, C, Ln, M, CR, B, W, F = (wb[n] for n in ['Setup','CLINs','Lines','Mods','CR_Log','Baseline','Weekly','Forecast'])
D = dt.datetime
pop0, pop1 = D(2026,7,6), D(2027,9,30)
S['B7'] = ctype; S['B8']='N00024-26-F-0001'; S['B9']='NAVSEA'; S['B10']='Sample '+ctype
S['B11']=pop0; S['B12']=pop1
cp = ctype.startswith('CPFF')
if ctype=='FFP': S['B14']=1500000
if cp: S['B13']='Y'; S['B15']=1300000; S['B16']=104000
if ctype=='T&M': S['B13']='Y'; S['B17']=1600000
if ctype=='CPFF-LOE': S['B18']=12000
S['B19']='Cost-to-cost'
S['B24']=95
S['B27']=basis; S['B28']=basis; S['B29']=basis
S['B31']='Weekly'; S['B32']='Friday'
S['B37']=60
for i,(n,fee) in enumerate([('Labor',0.08),('Services',0.04),('Materials',None),('Travel',None),('Other',0.02)]):
    S[f'B{46+i}']=n
    if fee is not None: S[f'C{46+i}']=fee
S['B55']=0.05; S['B56']='October'
for i,f in enumerate([1.0,1.03,1.06]): S[f'B{58+i}']=f
# CLINs
C['A5']='0001'; C['B5']='Valve overhaul'; C['A6']='0002'; C['B6']='Engineering support'
if ctype=='FFP': C['D5']=1000000; C['D6']=500000
if cp: C['E5']=900000; C['E6']=400000; C['F5']=72000; C['F6']=32000
if ctype=='T&M': C['G5']=1000000; C['G6']=600000
# Lines: code, desc, clin, type, earned, units, start, finish, ihrs, ibud, ghrs, gbud, feeovr, notes
lines = [
 ('1234.0001.001L','Valve overhaul labor','0001','Labor','Units',24,D(2026,7,10),D(2027,3,31),4000,380000,400,38000,None,''),
 ('1234.0001.002L','Engineering labor','0002','Labor','Percent',None,None,None,3000,300000,0,0,None,''),
 ('1234.0001.003L','PM support','0002','Labor','Level of effort',None,D(2026,7,6),D(2027,9,30),1500,135000,0,0,0.06,''),
 ('1234.0001.004M','Valve parts','0001','Materials','Percent',None,D(2026,8,1),D(2027,2,28),0,220000,0,15000,None,''),
 ('1234.0001.005T','Travel','0002','Travel','Level of effort',None,None,None,0,40000,0,0,None,''),
 ('1234.0001.006S','NDT services','0001','Services','Units',12,D(2026,9,1),D(2027,5,31),0,90000,0,0,None,''),
 ('1234.0001.001L','Valve overhaul labor - CLIN 2 share','0002','Labor','Units',10,D(2026,10,1),D(2027,6,30),800,76000,0,0,None,''),
 ('RISK-01','Worst case: bodies fail NDT','0001','Labor','Risk',None,None,None,None,None,None,None,None,'6 bodies x $9,500'),
]
for i,l in enumerate(lines):
    r=6+i
    for col,v in zip('BCDEFGHIJKLMPR', l):
        if v not in (None,''): Ln[f'{col}{r}']=v
# Mods
mods=[(D(2026,7,6),'P00000','Funding allotment','0001',600000),(D(2026,7,6),'P00000','Funding allotment','0002',300000),
      (D(2026,10,15),'P00001','Est cost / ceiling / price increase','0001',53000),(D(2026,12,1),'P00002','Funding allotment','0001',250000)]
if cp: mods += [(D(2026,10,15),'P00001','Fee increase','0001',4240),(D(2026,11,20),'P00003','Est cost increase (no fee)','0002',20000),(D(2027,3,1),'P00004','LOE hours increase','0002',500)]
for i,m in enumerate(mods):
    for col,v in zip('ABCDE',m): M[f'{col}{5+i}']=v
    M[f'F{5+i}']= 'CR-001' if i==2 else None
# CRs
crs=[('CR-001',D(2026,8,20),'Hull 1','0001','1234.0001.001L','Corroded bodies','Cost impact',55000,'Approved','RCC-1',D(2026,9,1),'P00001',53000,D(2026,10,15),None),
     ('CR-002',D(2026,10,5),'Hull 2','0001','1234.0001.004M','Extra seals','Cost impact',12000,'Submitted','RCC-2',D(2026,10,20),None,None,None,None),
     ('CR-003',D(2026,11,1),'Hull 2','0002','1234.0001.002L','Drawing update','Cost impact (no fee)',8000,'Identified',None,None,None,None,None,None),
     ('CR-004',D(2026,11,10),'Hull 1','0001','1234.0001.006S','Rejected NDT','Cost impact',5000,'Rejected','RCC-3',D(2026,11,15),None,None,None,D(2026,12,1)),
     ('CR-005',D(2026,11,12),'Hull 1','0001','1234.0001.001L','Info','Info only',None,'Closed - info only',None,None,None,None,None,None)]
for i,c in enumerate(crs):
    for col,v in zip('ABCDEFGHIJKLMNO',c):
        if v is not None: CR[f'{col}{6+i}']=v
# Baseline typed for lines 1 and 4 (hours / $), weeks 2..38
for w in range(2,39): B[f'{L(9+w)}8']=round(4400/37,1)
for w in range(5,35): B[f'{L(9+w)}11']=round(235000/30)
# Weekly: N weeks of actuals
NW=24
cum=[0.0]*7; cumc=[0.0]*7; prog=[0.0]*7
rates=[98,102,90,None,None,None,96]
for w in range(1,NW+1):
    col=L(9+w)
    if w%4==0: W[f'{col}8']='Y'
    if w==NW: W[f'{col}9']='Y'
    for i in range(7):
        if w==7 and i==1: continue   # blank week -> carry/zero
        hrs = 0 if rates[i] is None else rnd.uniform(60,140)*(0.5 if i in(2,6) else 1)
        cost = hrs*rates[i] if rates[i] else rnd.uniform(2000,9000)
        cum[i]+=hrs; cumc[i]+=cost
        if rates[i] is not None:
            W[f'{col}{11+i}'] = round(hrs if basis=='This week' else cum[i],1)
        W[f'{col}{96+i}'] = round(cost if basis=='This week' else cumc[i],2)
        if i in (0,5,6):  # units
            tot=lines[i][5]
            if w%3==0:
                inc=1
                prog[i]=min(tot,prog[i]+inc)
                W[f'{col}{187+i}'] = inc if basis=='This week' else prog[i]
        elif i in (1,3):
            prog[i]=min(1.0,prog[i]+rnd.uniform(0.01,0.05))
            W[f'{col}{187+i}']=round(prog[i],3)
    if w%2==0: W[f'{col}181']=round(rnd.uniform(20000,60000),2)
    if w in (8,20): W[f'{col}182']=1450000 if w==8 else 1520000
    if ctype=='T&M': W[f'{col}183']=round(sum(cumc[i] for i in (0,1,2,6))*1.1,2)
W[f'{L(9+20)}270']=D(2027,10,15); W[f'{L(9+20)}271']='Supplier late on bodies'
W[f'{L(9+22)}272']='Hull 2 delivery'; W[f'{L(9+22)}273']=D(2027,4,30); W[f'{L(9+23)}274']='Tracking to plan'
# Forecast
for w in range(NW+1, NW+30): F[f'{L(9+w)}8']=110   # line 1 weekly plan (hours)
F['F9']=150000                                         # line 2 typed ETC
for w in range(NW-2, NW+20): F[f'{L(9+w)}11']=3000      # line 4 weekly plan $ (some before data date: ignored)
F['E8']=101
F['F15']=57000                                          # risk amount
if 'asof' in opts: S['B41']=15
if 'monthly' in opts: S['B31']='Monthly'
if 'biweekly' in opts: S['B31']='Biweekly'; S['B32']='Wednesday'
if 'nofee' in opts:
    for i in range(8): S[f'C{46+i}']=None
    for r in range(6,46): Ln[f'P{r}']=None
if 'output' in opts: S['B19']='Output'
if 'nores' in opts: S['B55']=None
if 'noodc' in opts: S['B85']='N'; S['B86']='N'; S['B87']='N'
if 'lof' in opts: S['B13']='N'
if 'nopm' in opts:
    for r in range(270,275):
        for w in range(1,60): W[f'{L(9+w)}{r}']=None
wb.save(out)
