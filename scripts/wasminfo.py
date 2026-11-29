import sys
data=open(sys.argv[1],'rb').read()
pos=8
def leb(p):
    r=0;s=0
    while True:
        b=data[p];p+=1
        r|=(b&0x7f)<<s;s+=7
        if not b&0x80: return r,p
def name(p):
    n,p=leb(p); return data[p:p+n].decode('utf8','replace'),p+n
names={0:'custom',1:'type',2:'import',3:'function',4:'table',5:'memory',6:'global',7:'export',8:'start',9:'element',10:'code',11:'data',12:'datacount',13:'tag'}
while pos<len(data):
    sid=data[pos];pos+=1
    size,pos=leb(pos); end=pos+size
    label=names.get(sid,str(sid))
    if sid==0:
        nm,_=name(pos); label+=':'+nm
    print(f"section {label} size {size}")
    if sid==2:
        cnt,p=leb(pos); print(" imports",cnt)
        for _ in range(cnt):
            m,p=name(p); f,p=name(p); kind=data[p];p+=1
            extra=''
            if kind==0: _,p=leb(p)
            elif kind==1:
                p+=1; fl=data[p];p+=1; a,p=leb(p)
                if fl&1: b,p=leb(p)
            elif kind==2:
                fl,p=leb(p); a,p=leb(p); b=None
                if fl&1: b,p=leb(p)
                extra=f" memory flags={fl} (shared={bool(fl&2)}, 64bit={bool(fl&4)}) min={a} max={b}"
            elif kind==3: p+=2
            elif kind==4: p+=1; _,p=leb(p); extra=' TAG (exceptions)'
            print(f"  {['func','table','memory','global','tag'][kind]} {m}.{f}{extra}")
    if sid==5:
        cnt,p=leb(pos)
        for _ in range(cnt):
            fl,p=leb(p); a,p=leb(p); b=None
            if fl&1: b,p=leb(p)
            print(f"  memory flags={fl} shared={bool(fl&2)} 64bit={bool(fl&4)} min={a} max={b}")
    if sid==7:
        cnt,p=leb(pos); ex=[]
        for _ in range(cnt):
            n,p=name(p); k=data[p];p+=1; _,p=leb(p); ex.append(n)
        print(" exports",cnt, [e for e in ex if not e.startswith('Z3_') and not e.startswith('_Z3')][:60])
        print("  Z3_ exports:", len([e for e in ex if 'Z3_' in e]), [e for e in ex if 'Z3_' in e][:8])
    pos=end
