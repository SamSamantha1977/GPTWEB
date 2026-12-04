#!/usr/bin/env python3
"""Signed APK binary delta v1. A copy stream of identical APK ZIP compressed entries.
The .gptdelta is not directly installable: reconstruct and SHA-256-check an APK first.
Requires no external packages.
"""
import zipfile, struct, mmap, os, sys, hashlib
from pathlib import Path
MAGIC=b"GPTD2\x01"
def sha(src):
    h=hashlib.sha256()
    with open(src,"rb") as f:
        for chunk in iter(lambda:f.read(1024*1024),b""):h.update(chunk)
    return h.digest()
def ranges(f,z):
    result={}
    for inf in z.infolist():
        f.seek(inf.header_offset)
        header=f.read(30)
        vals=struct.unpack("<IHHHHHIIIHH",header)
        if vals[0]!=0x04034b50:raise ValueError("zip header")
        offset=inf.header_offset+30+vals[9]+vals[10]
        result[inf.filename]=(inf,offset)
    return result
def delta(old,new,patch):
    old_size=os.path.getsize(old);new_size=os.path.getsize(new)
    old_hash=sha(old);new_hash=sha(new)
    with open(old,"rb") as a,open(new,"rb") as b,zipfile.ZipFile(old) as az,zipfile.ZipFile(new) as bz:
        ar=ranges(a,az);br=ranges(b,bz)
        with mmap.mmap(a.fileno(),0,access=mmap.ACCESS_READ) as am, mmap.mmap(b.fileno(),0,access=mmap.ACCESS_READ) as bm:
            reused=[]
            for name,(binfo,boff) in br.items():
                if name not in ar:continue
                ainfo,aoff=ar[name]
                size=binfo.compress_size
                if size<1024 or size!=ainfo.compress_size or binfo.compress_type!=ainfo.compress_type or binfo.CRC!=ainfo.CRC:continue
                if am[aoff:aoff+size]==bm[boff:boff+size]:
                    reused.append((boff,aoff,size))
            reused.sort()
            parts=[];pos=0
            for target_off,source_off,length in reused:
                if target_off<pos:continue
                if target_off>pos:parts.append((b"L",pos,target_off-pos))
                parts.append((b"C",source_off,length))
                pos=target_off+length
            if pos<new_size:parts.append((b"L",pos,new_size-pos))
            with zipfile.ZipFile(patch,"w",compression=zipfile.ZIP_DEFLATED,compresslevel=6,allowZip64=True) as outer:
                with outer.open("patch.bin","w",force_zip64=True) as dst:
                    dst.write(MAGIC)
                    dst.write(struct.pack("<QQ",old_size,new_size))
                    dst.write(old_hash);dst.write(new_hash)
                    dst.write(struct.pack("<I",len(parts)))
                    for typ,offset,length in parts:
                        dst.write(typ)
                        if typ==b"C":dst.write(struct.pack("<QQ",offset,length))
                        else:
                            dst.write(struct.pack("<Q",length))
                            end=offset+length
                            while offset<end:
                                chunk=min(1024*1024,end-offset)
                                dst.write(bm[offset:offset+chunk])
                                offset+=chunk
    print("SOURCE_HASH",old_hash.hex(),"TARGET_HASH",new_hash.hex(),
        "PATCH_BYTES",os.path.getsize(patch),"REUSED",sum(x[2] for x in reused),
        "PARTS",len(parts),"OUTPUT",patch)
def rebuild(old,patch,out):
    old_size=os.path.getsize(old)
    with open(old,"rb") as source,zipfile.ZipFile(patch) as z, z.open("patch.bin") as reader:
        assert reader.read(6)==MAGIC,"header"
        base,target=struct.unpack("<QQ",reader.read(16))
        original_sha=reader.read(32);target_sha=reader.read(32)
        assert base==old_size and original_sha==sha(old),"base mismatch"
        count=struct.unpack("<I",reader.read(4))[0]
        if count>100000:raise ValueError("too many chunks")
        actual=0
        with open(out,"wb") as result:
            for index in range(count):
                typ=reader.read(1)
                if typ==b"C":
                    start,length=struct.unpack("<QQ",reader.read(16))
                    if start+length>old_size:raise ValueError("copy bounds")
                    source.seek(start)
                    src=source
                elif typ==b"L":
                    length=struct.unpack("<Q",reader.read(8))[0]
                    src=reader
                else:raise ValueError("unknown opcode")
                actual+=length
                if actual>target:raise ValueError("target overflow")
                while length:
                    part=src.read(min(length,1024*1024))
                    if not part:raise ValueError("short read")
                    result.write(part);length-=len(part)
        assert actual==target and reader.read(1)==b"","patch trailing"
    assert sha(out)==target_sha,"result sha failed"
    print("RECONSTRUCTED_OK",out,os.path.getsize(out))
if __name__=="__main__":
    if len(sys.argv)<5:raise SystemExit("usage: make OLD.apk NEW.apk PATCH.gptdelta REBUILT.apk")
    delta(*sys.argv[1:4])
    rebuild(sys.argv[1],sys.argv[3],sys.argv[4])
