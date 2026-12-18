"""Remove four ColorOS-only exported components without rebuilding the resource table."""
import struct

# Match declarations, never references or permissions. Shared classes still serve local documents.
OMIT = {
    ("service", "andes.oplus.documentsreader.backuprestore.DocumentsBRPluginService"),
    ("provider", "com.yozo.aigc.provider.AigcContentProvider"),
    ("provider", "emo.utils.AiChatDocumentProvider"),
    ("provider", "com.oplus.aiwriter.sdk.KitSdkProvider"),
}
ANDROID = "http://schemas.android.com/apk/res/android"


def check(condition, reason):
    if not condition:
        raise ValueError(f"Unexpected Android manifest: {reason}")


def trim(data):
    """Copy whole binary XML chunks, preserving string-pool indexes and attribute values."""
    def u32(pos):
        return struct.unpack_from("<I", data, pos)[0]

    def string(index):
        if index == 0xffffffff:
            return None
        check(index < count, "string index")
        pos = strings + u32(offsets + 4 * index)
        length = struct.unpack_from("<H", data, pos)[0]
        check(length < 0x8000 and pos + 2 + 2 * length <= end_pool, "UTF-16 string")
        return data[pos+2:pos+2+2*length].decode("utf-16-le")

    check(struct.unpack_from("<HHI", data) == (3, 8, len(data)), "root")
    result = bytearray(data[:8])
    pos = 8
    stack, removed = [], set()
    skipping = False
    while pos < len(data):
        kind, header, size = struct.unpack_from("<HHI", data, pos)
        check(8 <= header <= size and pos + size <= len(data), "chunk length")
        ext = pos + header
        if kind == 1:
            check(pos == 8 and header == 28 and not u32(pos+16) & 0x100, "string pool")
            count, offsets = u32(pos+8), ext
            strings, end_pool = pos + u32(pos+20), pos + size
        if kind == 0x102:
            tag = string(u32(ext+4))
            if stack == ["manifest", "application"] and tag in ("provider", "service"):
                start, stride, total = struct.unpack_from("<HHH", data, ext+8)
                check(stride >= 20 and ext+start+stride*total <= pos+size, "attributes")
                for i in range(total):
                    attr = ext + start + stride*i
                    if string(u32(attr)) == ANDROID and string(u32(attr+4)) == "name":
                        check(data[attr+15] == 3, "component class")
                        entry = (tag, string(u32(attr+16)))
                        if entry in OMIT:
                            check(entry not in removed, "duplicate component")
                            removed.add(entry)
                            skipping = True
                        break
            stack.append(tag)
        if not skipping:
            result.extend(data[pos:pos+size])
        if kind == 0x103:
            check(stack and stack.pop() == string(u32(ext+4)), "unbalanced element")
            if len(stack) == 2:
                skipping = False
        pos += size
    check(not stack and removed == OMIT, "ColorOS component set changed")
    struct.pack_into("<I", result, 4, len(result))
    print("Omitted manifest components:", ", ".join(sorted(x[1].split(".")[-1] for x in removed)))
    return bytes(result)
