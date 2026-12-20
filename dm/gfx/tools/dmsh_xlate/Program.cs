// Switch 原版着色器（Maxwell 机器码）→ SPIR-V（Ryujinx.Graphics.Shader 翻译器），供 B 路线离线出 metallib。
// 与 Ryujinx.ShaderTools 的区别：翻译器的「查询」按真实情况作答，而不是一律缺省值——
//   贴图类型 / 图像格式 / 顶点属性类型 / 片元输出类型 / 计算线程组大小取自作业文件（由映射表配对的 PC 反射给出，同槽号 = 同资源）；
//   窗口原点左上、深度 0..1（游戏实测 nvnDeviceSetWindowOriginMode / SetDepthMode）。
// 用法：dmsh_xlate <作业.json> <输出目录>
//   作业：[{ "key", "stage": "vs|ps|cs", "code": 机器码文件（图形 = 0x50 字节 SPH + 指令，计算 = 指令），
//            "tex": { "槽": "2d|2darray|cube|cubearray|3d|buffer|1d|1darray|2dms|2dmsarray", … }, "img": { "槽": { "type", "fmt" } },
//            "attr": { "位置": "float|sint|uint" }, "fout": { "目标": "float|sint|uint" }, "local": [x, y, z] }]
//   输出：<key>.spv 与 <key>.res.json（存储缓冲槽在 c0 的偏移等，贴图句柄 → 槽号的解码在出 metallib 的脚本里做）
// Original Switch shaders (Maxwell machine code) → SPIR-V (the Ryujinx.Graphics.Shader translator), for route B's offline metallib build.
// Difference from Ryujinx.ShaderTools: the translator's "queries" are answered truthfully rather than always with defaults -
//   texture type / image format / vertex attribute type / fragment output type / compute thread group size come from the job file (given by the PC reflection paired via the mapping table; same slot number = same resource);
//   window origin upper-left, depth 0..1 (measured from the game: nvnDeviceSetWindowOriginMode / SetDepthMode).
// Usage: dmsh_xlate <job.json> <output dir>
//   Job: [{ "key", "stage": "vs|ps|cs", "code": machine code file (graphics = 0x50-byte SPH + instructions, compute = instructions),
//           "tex": { "slot": "2d|2darray|cube|cubearray|3d|buffer|1d|1darray|2dms|2dmsarray", ... }, "img": { "slot": { "type", "fmt" } },
//           "attr": { "location": "float|sint|uint" }, "fout": { "target": "float|sint|uint" }, "local": [x, y, z] }]
//   Output: <key>.spv and <key>.res.json (offsets of storage buffer slots in c0, etc.; decoding texture handle → slot number is done in the script that builds the metallib)
using Ryujinx.Common.Memory;
using Ryujinx.Graphics.Shader;
using Ryujinx.Graphics.Shader.Translation;
using System;
using System.Buffers.Binary;
using System.Collections.Generic;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;
using System.Text.Json;
using System.Text.Json.Nodes;

static unsafe class SwshXlate
{
    const int TexBase = 0x168, SampBase = 0x568, ImgBase = 0x120;
    static readonly int[] StageNo = { 0, 1, 2, 3, 4, 5 }; // vs, hs, ds, gs, ps, cs

    sealed class Accessor : IGpuAccessor
    {
        readonly byte[] _code; readonly JsonObject _job; int _binding = 1; public readonly List<string> Notes = new();
        readonly byte[] _c1;
        public Accessor(byte[] code, byte[] c1, JsonObject job = null) { _code = code; _c1 = c1 ?? Array.Empty<byte>(); _job = job; }
        public uint ConstantBuffer1Read(int offset) { if (offset >= 0 && offset + 4 <= _c1.Length) return BitConverter.ToUInt32(_c1, offset); Notes.Add($"c1 读越界 +{offset:X}"); return 0; }
        public SetBindingPair CreateConstantBufferBinding(int index) => new(0, _binding++);
        public SetBindingPair CreateImageBinding(int count, bool isBuffer) { int b = _binding; _binding += count; return new(0, b); }
        public SetBindingPair CreateStorageBufferBinding(int index) => new(0, _binding++);
        public SetBindingPair CreateTextureBinding(int count, bool isBuffer) { int b = _binding; _binding += count; return new(0, b); }
        public ReadOnlySpan<ulong> GetCode(ulong address, int minimumSize) => MemoryMarshal.Cast<byte, ulong>(new ReadOnlySpan<byte>(_code)[(int)address..]);
        public int QuerySamplerArrayLengthFromPool() => 32;
        public int QueryTextureArrayLengthFromBuffer(int slot) => 32;
        public int QueryTextureArrayLengthFromPool() => 32;

        string Get(string table, int slot) => _job != null && _job[table] is JsonObject t && t[slot.ToString()] is JsonNode n ? (n is JsonObject o ? (string)o["type"] : (string)n) : null;
        int TexSlot(int handle, int cbufSlot)
        {
            (int off0, _, _) = TextureHandle.UnpackOffsets(handle);
            int bytes = off0 * 4;
            return (cbufSlot < 0 || (cbufSlot & 0xffff) == 2) && bytes >= TexBase && bytes < SampBase && (bytes - TexBase) % 8 == 0 ? (bytes - TexBase) / 8 : -1;
        }
        public SamplerType QuerySamplerType(int handle, int cbufSlot = -1)
        {
            int slot = TexSlot(handle, cbufSlot);
            string t = slot >= 0 ? Get("tex", slot) ?? Get("img", slot) : null;
            if (t == null) { Notes.Add($"贴图句柄 {handle:X}"); return SamplerType.Texture2D; }
            return t switch
            {
                "1d" => SamplerType.Texture1D, "1darray" => SamplerType.Texture1D | SamplerType.Array,
                "buffer" => SamplerType.TextureBuffer, "2d" => SamplerType.Texture2D, "2darray" => SamplerType.Texture2D | SamplerType.Array,
                "2dms" => SamplerType.Texture2D | SamplerType.Multisample, "2dmsarray" => SamplerType.Texture2D | SamplerType.Multisample | SamplerType.Array,
                "3d" => SamplerType.Texture3D, "cube" => SamplerType.TextureCube, "cubearray" => SamplerType.TextureCube | SamplerType.Array,
                _ => SamplerType.Texture2D,
            };
        }
        public TextureFormat QueryTextureFormat(int handle, int cbufSlot = -1)
        {
            int slot = TexSlot(handle, cbufSlot);
            string f = _job != null && _job["img"] is JsonObject t && slot >= 0 && t[slot.ToString()] is JsonObject o ? (string)o["fmt"] : null;
            if (f == null) return TextureFormat.R8G8B8A8Unorm;
            return Enum.TryParse(f, true, out TextureFormat tf) ? tf : TextureFormat.R8G8B8A8Unorm;
        }
        int Local(int i) => _job != null && _job["local"] is JsonArray a && a.Count > i ? (int)a[i] : 1;
        public int QueryComputeLocalSizeX() => Local(0);
        public int QueryComputeLocalSizeY() => Local(1);
        public int QueryComputeLocalSizeZ() => Local(2);
        public int QueryComputeSharedMemorySize() => _job != null && _job["shared"] is JsonNode n ? (int)n : 0;
        static AttributeType Attr(string s) => s switch { "sint" => AttributeType.Sint, "uint" => AttributeType.Uint, _ => AttributeType.Float };
        public GpuGraphicsState QueryGraphicsState()
        {
            Array32<AttributeType> attr = default; Array8<AttributeType> fout = default;
            if (_job != null && _job["attr"] is JsonObject a) foreach (var kv in a) attr[int.Parse(kv.Key)] = Attr((string)kv.Value);
            if (_job != null && _job["fout"] is JsonObject f) foreach (var kv in f) fout[int.Parse(kv.Key)] = Attr((string)kv.Value);
            return new GpuGraphicsState(false, InputTopology.Triangles, false, TessPatchType.Triangles, TessSpacing.EqualSpacing,
                false, false, false, false, false, 1f, AlphaTestOp.Always, 0f, attr, false, fout, false, false, true, false);
        }
        public bool QueryHostSupportsTextureShadowLod() => true;
        public bool QueryHostReducedPrecision() => _job == null || (_job["reduced"] is JsonNode n && (bool)n);
    }

    static byte[] VertexAb(byte[] code, byte[] ctl)
    {
        if (code.Length < 0x80 || ctl.Length < 0x760 || BinaryPrimitives.ReadUInt32LittleEndian(code) != 0x12345678u) return null;
        uint w0 = BinaryPrimitives.ReadUInt32LittleEndian(code.AsSpan(0x30));
        if ((w0 & 0x1f) != 1 || ((w0 >> 10) & 0xf) != 0) return null;
        uint aSph = BinaryPrimitives.ReadUInt32LittleEndian(ctl.AsSpan(0x748));
        uint aLen = BinaryPrimitives.ReadUInt32LittleEndian(ctl.AsSpan(0x74c));
        uint bSph = BinaryPrimitives.ReadUInt32LittleEndian(ctl.AsSpan(0x754));
        uint bLen = BinaryPrimitives.ReadUInt32LittleEndian(ctl.AsSpan(0x758));
        if (aSph == 0 && aLen == 0 && bSph == 0 && bLen == 0) return null;
        if (aSph != 0x30 || bSph < 0x80 || bSph > code.Length - 0x50 || bSph + bLen > code.Length || (aLen - 0x50) % 32 != 0 || (bLen - 0x50) % 32 != 0) return null;
        uint bw0 = BinaryPrimitives.ReadUInt32LittleEndian(code.AsSpan((int)bSph));
        if ((bw0 & 0x1f) != 1 || ((bw0 >> 10) & 0xf) != 1) return null;
        uint[] sa = new uint[20], sb = new uint[20], sph = new uint[20];
        for (int i = 0; i < 20; i++) { sa[i] = BinaryPrimitives.ReadUInt32LittleEndian(code.AsSpan((int)aSph + i * 4)); sb[i] = BinaryPrimitives.ReadUInt32LittleEndian(code.AsSpan((int)bSph + i * 4)); }
        sph[0] = sb[0] | (sa[0] & ~(0xfu << 10));
        for (int i = 1; i <= 3; i++) sph[i] = Math.Max(sa[i] & 0xffffffu, sb[i] & 0xffffffu) | (sb[i] & ~0xffffffu);
        sph[4] = sb[4];
        for (int i = 5; i < 20; i++) sph[i] = sa[i] | sb[i];
        byte[] av = new byte[aLen - 0x50];
        Array.Copy(code, aSph + 0x50, av, 0, av.Length);
        for (int o = 0; o < av.Length; o += 8)
        {
            if (o % 32 == 0) continue;
            ulong ins = BinaryPrimitives.ReadUInt64LittleEndian(av.AsSpan(o));
            if ((ins >> 52) == 0xe30 && (ins & 0x1f) == 0xf)
            {
                ulong repl = (0xe24ul << 52) | (((ulong)(av.Length - (o + 8)) & 0xfffffful) << 20) | (ins & 0xffffful);
                BinaryPrimitives.WriteUInt64LittleEndian(av.AsSpan(o), repl);
            }
        }
        using var ms = new MemoryStream();
        ms.Write(code, 0, 0x30);
        for (int i = 0; i < 20; i++) { Span<byte> tmp = stackalloc byte[4]; BinaryPrimitives.WriteUInt32LittleEndian(tmp, sph[i]); ms.Write(tmp); }
        ms.Write(av);
        ms.Write(code, (int)(bSph + 0x50), (int)(bLen - 0x50));
        return ms.ToArray();
    }

    static uint[] PostProcessSpv(byte[] rawSpv, int stage, bool fixZ)
    {
        var w = new List<uint>(MemoryMarshal.Cast<byte, uint>(rawSpv).ToArray());
        // 1. Remap bindings: binding * 6 + stage
        for (int i = 5; i < w.Count;)
        {
            uint wc = w[i] >> 16, op = w[i] & 0xffff;
            if (wc == 0) break;
            if (op == 71 && wc >= 4 && w[i + 2] == 33) w[i + 3] = w[i + 3] * 6 + (uint)stage;
            i += (int)wc;
        }
        // 2. Fix BL2 depth remap on VS
        if (stage == 0 && fixZ)
        {
            uint one = 0, zero = 0, half = 0;
            for (int i = 5; i < w.Count;)
            {
                uint wc = w[i] >> 16, op = w[i] & 0xffff;
                if (wc == 0) break;
                if (op == 43 && wc >= 4)
                {
                    if (w[i + 3] == 0x3f800000u) one = w[i + 2];
                    else if (w[i + 3] == 0u) zero = w[i + 2];
                    else if (w[i + 3] == 0x3f000000u) half = w[i + 2];
                }
                i += (int)wc;
            }
            if (one != 0 && zero != 0 && half != 0)
            {
                for (int i = 5; i < w.Count;)
                {
                    uint wc = w[i] >> 16, op = w[i] & 0xffff;
                    if (wc == 0) break;
                    if (op == 12 && wc >= 8 && w[i + 4] == 50 && w[i + 6] == half) { w[i + 6] = one; w[i + 7] = zero; }
                    i += (int)wc;
                }
            }
        }
        // 3. Trim unsupported capabilities & extensions (py_trim)
        var caps = new HashSet<uint>(); var ops = new HashSet<uint>(); var builtins = new HashSet<uint>();
        var fw = new HashSet<uint>(); var iw = new HashSet<uint>(); var modes = new HashSet<uint>();
        for (int i = 5; i < w.Count;)
        {
            uint wc = w[i] >> 16, op = w[i] & 0xffff;
            if (wc == 0) break;
            ops.Add(op);
            if (op == 17 && wc >= 2) caps.Add(w[i + 1]);
            else if (op == 22 && wc >= 3) fw.Add(w[i + 2]);
            else if (op == 21 && wc >= 3) iw.Add(w[i + 2]);
            else if (op == 71 && wc >= 4 && w[i + 2] == 11) builtins.Add(w[i + 3]);
            else if (op == 72 && wc >= 5 && w[i + 3] == 11) builtins.Add(w[i + 4]);
            else if ((op == 16 || op == 331) && wc >= 3) modes.Add(w[i + 2]);
            i += (int)wc;
        }
        bool hasGroup = false; for (uint o = 333; o <= 366; o++) if (ops.Contains(o)) hasGroup = true;
        bool hasGroupBi = false; foreach (uint b in new uint[] { 36, 37, 38, 39, 40, 41, 4416, 4417, 4418, 4419, 4420 }) if (builtins.Contains(b)) hasGroupBi = true;
        bool hasBallotBi = false; foreach (uint b in new uint[] { 4416, 4417, 4418, 4419, 4420 }) if (builtins.Contains(b)) hasBallotBi = true;
        bool hasDrawBi = builtins.Contains(4424) || builtins.Contains(4425) || builtins.Contains(4426);
                var allowedCaps = new HashSet<uint> {
            0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17,
            21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36, 37,
            40, 41, 42, 43, 44, 45, 46, 47, 48, 49, 50, 51, 52, 53, 54, 55, 56, 57,
            61, 62, 63, 64, 65, 66, 67, 68, 4423, 4427, 4433, 4434, 4439, 4445
        };
        var drop = new HashSet<uint>();
        void CheckDrop(uint cap, bool needed) { if (caps.Contains(cap) && !needed) drop.Add(cap); }
        CheckDrop(10, fw.Contains(64)); CheckDrop(9, fw.Contains(16));
        CheckDrop(11, iw.Contains(64)); CheckDrop(22, iw.Contains(16));
        CheckDrop(61, hasGroup || hasGroupBi);
        CheckDrop(62, ops.Contains(334) || ops.Contains(335) || ops.Contains(336));
        bool hasArith = false; for (uint o = 349; o <= 364; o++) if (ops.Contains(o)) hasArith = true; CheckDrop(63, hasArith);
        bool hasBallot = false; for (uint o = 337; o <= 344; o++) if (ops.Contains(o)) hasBallot = true; CheckDrop(64, hasBallot || hasBallotBi);
        CheckDrop(65, ops.Contains(345) || ops.Contains(346));
        CheckDrop(66, ops.Contains(347) || ops.Contains(348));
        CheckDrop(68, ops.Contains(365) || ops.Contains(366));
        CheckDrop(4427, hasDrawBi);
        foreach (uint c in caps) if (!allowedCaps.Contains(c)) drop.Add(c);
        bool dropStencilExport = drop.Contains(5378);
        var trimmed = new List<uint>(w.Count);
        for (int k = 0; k < 5; k++) trimmed.Add(w[k]);
        for (int i = 5; i < w.Count;)
        {
            uint wc = w[i] >> 16, op = w[i] & 0xffff;
            if (wc == 0) break;
            if (op == 17 && wc >= 2 && drop.Contains(w[i + 1])) { i += (int)wc; continue; }
            if (op == 10) { i += (int)wc; continue; } // Strip all OpExtension declarations (not allowed by engine)
            if (dropStencilExport && op == 71 && wc >= 4 && w[i + 2] == 11 && w[i + 3] == 5014) { i += (int)wc; continue; }
            for (int k = 0; k < wc; k++) trimmed.Add(w[i + k]);
            i += (int)wc;
        }

        // 4. Inject StorageImageRead/WriteWithoutFormat (55/56) when Format=Unknown (0) is read/written
        var fmtMap = new Dictionary<uint, uint>(); var tyMap = new Dictionary<uint, uint>(); var haveCaps = new HashSet<uint>(); var addCaps = new List<uint>();
        for (int i = 5; i < trimmed.Count;)
        {
            uint wc = trimmed[i] >> 16, op = trimmed[i] & 0xffff;
            if (wc == 0) break;
            if (op == 17 && wc >= 2) haveCaps.Add(trimmed[i + 1]);
            else if (op == 25 && wc >= 9) fmtMap[trimmed[i + 1]] = trimmed[i + 8];
            else if (op == 61 && wc >= 4) tyMap[trimmed[i + 2]] = trimmed[i + 1];
            i += (int)wc;
        }
        for (int i = 5; i < trimmed.Count;)
        {
            uint wc = trimmed[i] >> 16, op = trimmed[i] & 0xffff;
            if (wc == 0) break;
            if (op == 98 || op == 99)
            {
                uint img = op == 98 ? trimmed[i + 3] : trimmed[i + 1];
                uint cap = op == 98 ? 55u : 56u;
                if (tyMap.TryGetValue(img, out uint tid) && fmtMap.TryGetValue(tid, out uint f) && f == 0 && !haveCaps.Contains(cap) && !addCaps.Contains(cap)) addCaps.Add(cap);
            }
            i += (int)wc;
        }
        foreach (uint c in addCaps) { trimmed.Insert(5, c); trimmed.Insert(5, (2u << 16) | 17u); }
        return trimmed.ToArray();
    }

    static byte[] BuildXgsBundle(int stage, byte[] c1, uint[] spv, ShaderProgram p)
    {
        var deco = new Dictionary<uint, Dictionary<uint, uint>>();
        var types = new Dictionary<uint, (uint op, uint[] args)>();
        var ptr = new Dictionary<uint, (uint sc, uint pt)>();
        var varMap = new Dictionary<uint, (uint pt, uint sc)>();
        var names = new Dictionary<uint, string>();
        var consts = new Dictionary<uint, uint>();
        var caps = new HashSet<uint>();
        for (int i = 5; i < spv.Length;)
        {
            uint wc = spv[i] >> 16, op = spv[i] & 0xffff;
            if (wc == 0) break;
            if (op == 17 && wc >= 2) caps.Add(spv[i + 1]);
            else if (op == 43 && wc >= 4) consts[spv[i + 2]] = spv[i + 3];
            else if (op == 5 && wc >= 3) { byte[] nb = MemoryMarshal.AsBytes(spv.AsSpan(i + 2, (int)wc - 2)).ToArray(); int z = Array.IndexOf(nb, (byte)0); names[spv[i + 1]] = Encoding.UTF8.GetString(nb, 0, z >= 0 ? z : nb.Length); }
            else if (op == 71 && wc >= 3) { if (!deco.TryGetValue(spv[i + 1], out var d)) deco[spv[i + 1]] = d = new(); d[spv[i + 2]] = wc >= 4 ? spv[i + 3] : 1u; }
            else if (op >= 19 && op <= 30) types[spv[i + 1]] = (op, spv.AsSpan(i + 2, (int)wc - 2).ToArray());
            else if (op == 32 && wc >= 4) ptr[spv[i + 1]] = (spv[i + 2], spv[i + 3]);
            else if (op == 59 && wc >= 4) varMap[spv[i + 2]] = (spv[i + 1], spv[i + 3]);
            i += (int)wc;
        }
        var byBind = new Dictionary<uint, (uint vid, uint tid, uint sc)>();
        foreach (var kv in varMap)
            if (deco.TryGetValue(kv.Key, out var d) && d.TryGetValue(33, out uint b) && (kv.Value.sc == 0 || kv.Value.sc == 2 || kv.Value.sc == 12))
                byBind[b] = (kv.Key, ptr[kv.Value.pt].pt, kv.Value.sc);

        uint Vbind(int b) => (uint)(b * 6 + stage);
        uint BlockBytes(uint tid)
        {
            if (types.TryGetValue(tid, out var t) && t.op == 30 && t.args.Length > 0 && types.TryGetValue(t.args[0], out var m0) && m0.op == 28 && m0.args.Length > 1)
                return 16u * (consts.TryGetValue(m0.args[1], out uint cnt) ? cnt : 0u);
            return 0;
        }

        var rawBindings = new List<(uint binding, uint type, uint count, uint size, uint source, uint slot, uint sampler, uint flags)>();
        uint supB = Vbind(0);
        if (byBind.TryGetValue(supB, out var sup) && names.TryGetValue(sup.vid, out string sname) && sname == "support_buffer")
            rawBindings.Add((supB, 6, 1, 1392, 1, 0, 0xffffffffu, 0));

        foreach (var b in p.Info.CBuffers)
        {
            uint vb = Vbind(b.Binding);
            var (_, tid, _) = byBind[vb];
            int n = b.Slot;
            uint src = (n >= 3 && n <= 16) ? 2u : (n == 1 ? 4u : (n == 0 ? 5u : 6u));
            uint sl = (n >= 3 && n <= 16) ? (uint)(n - 3) : 0u;
            rawBindings.Add((vb, 6, 1, BlockBytes(tid), src, sl, 0xffffffffu, 0));
        }

        int sbase = stage == 0 ? 0x110 : stage == 5 ? 0x310 : stage == 4 ? 0x510 : -1;
        foreach (var b in p.Info.SBuffers)
        {
            uint vb = Vbind(b.Binding);
            var (_, tid, _) = byBind[vb];
            int off = b.SbCbSlot == 0 ? b.SbCbOffset * 4 : -1;
            if (off < 0) return null;
            uint src, sl;
            if (stage == 5 && off >= 0x210 && off < 0x310 && (off - 0x210) % 16 == 0) { src = 2; sl = (uint)((off - 0x210) / 16); }
            else if (sbase >= 0 && off >= sbase && off - sbase < 0x100 && (off - sbase) % 16 == 0) { src = 3; sl = (uint)((off - sbase) / 16); }
            else return null;
            rawBindings.Add((vb, 7, 1, BlockBytes(tid), src, sl, 0xffffffffu, 0));
        }

        void AddTexOrImg(IEnumerable<TextureDescriptor> list, bool isImg)
        {
            foreach (var t in list)
            {
                uint vb = Vbind(t.Binding);
                var (_, tid, _) = byBind[vb];
                var it = types[tid];
                while (it.op == 27 || it.op == 28 || it.op == 29) { tid = it.args[0]; it = types[tid]; }
                uint st = it.args[0], dim = it.args[1], depth = it.args[2], arrayed = it.args[3], ms = it.args[4], fmt = it.args[6];
                var sop = types[st];
                uint skind = sop.op == 22 ? 0u : (sop.args.Length > 1 && sop.args[1] != 0 ? 2u : 1u);

                int slots = t.CbufSlot, h = t.HandleIndex;
                int tb = slots >= 0 ? (slots & 0xffff) : 2;
                int sb = (slots >= 0 && (slots >> 16) != 0) ? ((slots >> 16) - 1) : tb;
                int o0 = h & 0x3fff, o1 = (h >> 14) & 0x3fff, ty = (h >> 28) & 0xf;
                int? SlotOf(int word, int bse, int cb) => (cb == 2 && word * 4 >= bse && (word * 4 - bse) % 8 == 0) ? (word * 4 - bse) / 8 : null;
                int[] words = ty != 0 ? new[] { o0, o1 } : new[] { o0 };

                int? slot = null, samp = null;
                if (isImg)
                {
                    foreach (int w0 in words) if (w0 * 4 >= ImgBase && w0 * 4 < TexBase) { slot = SlotOf(w0, ImgBase, tb); if (slot != null) break; }
                }
                else
                {
                    foreach (int w0 in words) if (w0 * 4 < SampBase) { slot = SlotOf(w0, TexBase, tb); if (slot != null) break; }
                    foreach (int w0 in words) if (w0 * 4 >= SampBase) { samp = SlotOf(w0, SampBase, sb); if (samp != null) break; }
                }
                if (slot == null) throw new Exception("unmapped tex/img slot");
                uint vtype = !isImg ? (dim == 5 ? 4u : 1u) : (dim == 5 ? 5u : 3u);
                uint src = !isImg ? 7u : 8u;
                uint sampOut = (!isImg && ty != 0 && samp != null) ? (uint)samp.Value : 0xffffffffu;
                uint flags = (1u << 31) | (dim << 8) | (arrayed << 12) | (ms << 13) | ((depth == 1 ? 1u : 0u) << 14) | (skind << 16);
                if (isImg && fmt == 0) { if (caps.Contains(56)) flags |= 1u; if (caps.Contains(55)) flags |= 2u; }
                rawBindings.Add((vb, vtype, 1, 0, src, (uint)slot.Value, sampOut, flags));
            }
        }
        AddTexOrImg(p.Info.Textures, false);
        AddTexOrImg(p.Info.Images, true);
        rawBindings.Sort((a, b) => a.binding.CompareTo(b.binding));

        var inputs = new SortedSet<uint>();
        if (stage == 0)
            foreach (var kv in varMap)
                if (kv.Value.sc == 1 && deco.TryGetValue(kv.Key, out var d) && d.TryGetValue(30, out uint loc) && !d.ContainsKey(11))
                    inputs.Add(loc);

        int c1Pad = (c1.Length + 3) & ~3;
        byte[] c1Aligned = new byte[c1Pad];
        Array.Copy(c1, c1Aligned, c1.Length);

        using var ms = new MemoryStream();
        using var bw = new BinaryWriter(ms);
        bw.Write(0x31534758u); bw.Write(1u); bw.Write((uint)stage);
        bw.Write((uint)rawBindings.Count); bw.Write((uint)inputs.Count);
        bw.Write((uint)c1Aligned.Length); bw.Write((uint)(spv.Length * 4)); bw.Write(0u);
        foreach (var b in rawBindings)
        {
            bw.Write(b.binding); bw.Write(b.type); bw.Write(b.count); bw.Write(b.size);
            bw.Write(b.source); bw.Write(b.slot); bw.Write(b.sampler); bw.Write(b.flags);
        }
        foreach (uint loc in inputs) bw.Write(loc);
        bw.Write(c1Aligned);
        bw.Write(MemoryMarshal.AsBytes(spv.AsSpan()));
        return ms.ToArray();
    }

    [UnmanagedCallersOnly(EntryPoint = "dm_xlate_shader")]
    public static int TranslateLive(byte* codePtr, int codeLen, byte* ctlPtr, int ctlLen, int isBl2, byte** outPtr, int* outLen)
    {
        if (codePtr == null || ctlPtr == null || codeLen < 0x38 || outPtr == null || outLen == null) return -1;
        try
        {
            byte[] codeFull = new Span<byte>(codePtr, codeLen).ToArray();
            byte[] ctl = new Span<byte>(ctlPtr, ctlLen).ToArray();
            bool isGfx = BinaryPrimitives.ReadUInt32LittleEndian(codeFull) == 0x12345678u;
            int stage = 5;
            if (isGfx)
            {
                if (codeFull.Length < 0x50) return -2;
                uint sph0 = BinaryPrimitives.ReadUInt32LittleEndian(codeFull.AsSpan(0x30));
                int st = (int)((sph0 >> 10) & 0xf);
                stage = st switch { 0 or 1 => 0, 2 => 1, 3 => 2, 4 => 3, 5 => 4, _ => -1 };
                if (stage < 0) return -3;
            }
            uint c1o = BinaryPrimitives.ReadUInt32LittleEndian(ctl.AsSpan(0x700));
            uint c1t = BinaryPrimitives.ReadUInt32LittleEndian(ctl.AsSpan(0x704));
            byte[] c1 = (c1t > c1o && 0x38 + c1t <= (uint)codeFull.Length) ? codeFull.AsSpan((int)(0x38 + c1o), (int)(c1t - c1o)).ToArray() : Array.Empty<byte>();
            byte[] code = codeFull;
            if (stage == 0 && isBl2 != 0)
            {
                byte[] ab = VertexAb(code, ctl);
                if (ab != null) code = ab;
            }
            if (isGfx) code = code.AsSpan(0x30).ToArray();

            var acc = new Accessor(code, c1);
            var flags = stage == 5 ? TranslationFlags.Compute : 0;
            var ctx = Translator.CreateContext(0, acc, new TranslationOptions(TargetLanguage.Spirv, TargetApi.Vulkan, flags));
            ShaderProgram p = ctx.Translate();
            uint[] spv = PostProcessSpv(p.BinaryCode, stage, isBl2 != 0);
            byte[] xgs = BuildXgsBundle(stage, c1, spv, p);
            if (xgs == null || xgs.Length < 32) return -4;

            void* mem = NativeMemory.Alloc((nuint)xgs.Length);
            xgs.AsSpan().CopyTo(new Span<byte>(mem, xgs.Length));
            *outPtr = (byte*)mem;
            *outLen = xgs.Length;
            return 0;
        }
        catch { return -99; }
    }

    [UnmanagedCallersOnly(EntryPoint = "dm_xlate_free")]
    public static void FreeLive(byte* ptr) { if (ptr != null) NativeMemory.Free(ptr); }

    static int Main(string[] args)
    {
        if (args.Length == 1 && args[0] == "--source-sha")
        {
            var asm = typeof(SwshXlate).Assembly; var ms = new MemoryStream();
            foreach (var n in new[] { "src0", "src1" }) asm.GetManifestResourceStream(n).CopyTo(ms);
            Console.WriteLine(Convert.ToHexString(System.Security.Cryptography.SHA256.HashData(ms.ToArray()))[..16].ToLowerInvariant());
            return 0;
        }
        var jobs = JsonNode.Parse(File.ReadAllText(args[0])).AsArray(); string outDir = args[1]; Directory.CreateDirectory(outDir);
        int ok = 0, bad = 0;
        foreach (JsonObject job in jobs)
        {
            string key = (string)job["key"];
            try
            {
                byte[] code = File.ReadAllBytes((string)job["code"]);
                byte[] c1 = job["c1"] is JsonNode h ? Convert.FromHexString((string)h) : Array.Empty<byte>();
                var acc = new Accessor(code, c1, job);
                var flags = (job["debug"] is JsonNode dbg && !(bool)dbg ? 0 : TranslationFlags.DebugMode) | ((string)job["stage"] == "cs" ? TranslationFlags.Compute : 0);
                var ctx = Translator.CreateContext(0, acc, new TranslationOptions(TargetLanguage.Spirv, TargetApi.Vulkan, flags));
                ShaderProgram p = ctx.Translate();
                File.WriteAllBytes(Path.Combine(outDir, key + ".spv"), p.BinaryCode);
                var res = new JsonObject
                {
                    ["key"] = key, ["stage"] = (string)job["stage"], ["notes"] = new JsonArray(acc.Notes.ConvertAll(n => (JsonNode)n).ToArray()),
                    ["cbufs"] = new JsonArray(), ["sbufs"] = new JsonArray(), ["textures"] = new JsonArray(), ["images"] = new JsonArray(),
                    ["uses_frag_coord"] = p.Info.UsesFragCoord, ["frag_out_map"] = p.Info.FragmentOutputMap,
                };
                foreach (var b in p.Info.CBuffers) res["cbufs"].AsArray().Add(new JsonObject { ["binding"] = b.Binding, ["slot"] = b.Slot });
                foreach (var b in p.Info.SBuffers) res["sbufs"].AsArray().Add(new JsonObject { ["binding"] = b.Binding, ["slot"] = b.Slot, ["cb_slot"] = b.SbCbSlot, ["cb_offset"] = b.SbCbOffset, ["flags"] = (int)b.Flags });
                foreach (var (list, name) in new[] { (p.Info.Textures, "textures"), (p.Info.Images, "images") })
                    foreach (var t in list) res[name].AsArray().Add(new JsonObject { ["binding"] = t.Binding, ["type"] = (int)t.Type, ["format"] = t.Format.ToString(), ["cbuf_slot"] = t.CbufSlot, ["handle"] = t.HandleIndex, ["array"] = t.ArrayLength, ["separate"] = t.Separate, ["flags"] = (int)t.Flags });
                File.WriteAllText(Path.Combine(outDir, key + ".res.json"), res.ToJsonString(new JsonSerializerOptions { WriteIndented = true }));
                ok++;
            }
            catch (Exception e) { bad++; Console.Error.WriteLine($"【红】{key}：{e.GetType().Name}：{e.Message.Split('\n')[0]}"); }
        }
        Console.WriteLine($"翻译 {ok} 成功，{bad} 失败");
        return bad == 0 ? 0 : 1;
    }
}
