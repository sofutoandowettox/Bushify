import io
def read_chunk(raw):
    f=io.BytesIO(raw)
    def number(n):
        return int.from_bytes(f.read(n),"big",signed=True)
    def string():
        return f.read(int.from_bytes(f.read(2),"big"))
    def tag(t):
        if 1<=t<=6: return number((1,2,4,8,4,8)[t-1])
        if t==8: return string()
        if t==9:
            subtype=number(1)
            return [tag(subtype) for _ in range(number(4))]
        if t==10:
            obj={}
            while subtype:=number(1):
                key=string()
                obj[key]=tag(subtype)
            return obj
        return f.read(number(4)*{7:1,11:4,12:8}[t])
    assert number(1)==10
    string()
    return tag(10)


import zlib
def read_region(world,layer,x,z):
    path=world/layer/f"r.{x//512}.{z//512}.mca"
    if not path.exists():return {}
    with path.open('rb') as f:
        f.seek(4*((x//16)%32+32*((z//16)%32)))
        off=int.from_bytes(f.read(3),'big')
        if not off:return {}
        f.seek(4096*off)
        size=int.from_bytes(f.read(4),"big")
        assert f.read(1)==bytes([2])
        return read_chunk(zlib.decompress(f.read(size-1)))
def block(c,x,y,z):
    s=next(s for s in c[b"sections"] if s[b"Y"]==y//16)[b"block_states"]
    palette=s[b"palette"]
    bits=max(4,(len(palette)-1).bit_length())
    i=x%16+z%16*16+y%16*256
    n=64//bits
    k=i//n*8
    word=int.from_bytes(s.get(b"data",b"")[k:k+8],"big")
    return palette[(word>>(bits*(i%n)))&((1<<bits)-1)][b"Name"].decode().removeprefix("minecraft:")
