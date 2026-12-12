package ets2painelweb.telemetry;

import static ets2painelweb.Language.tr;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

public final class TelemetrySnapshot {

    private final TelemetryStructLayout layout;
    private final ByteBuffer littleEndianBytes;

    public TelemetrySnapshot(TelemetryStructLayout layout, byte[] data) {
        if (data.length < layout.totalBytes())
            throw new IllegalArgumentException(tr("Буфер меньше структуры: ", "Buffer smaller than struct: ") + data.length + " < " + layout.totalBytes());
        this.layout = layout;
        this.littleEndianBytes = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
    }

    public static TelemetrySnapshot allZerosForDisconnectedGame(TelemetryStructLayout layout) {
        return new TelemetrySnapshot(layout, new byte[layout.totalBytes()]);
    }

    private int offsetOf(String name, int index, TelemetryStructLayout.Type expected) {
        TelemetryStructLayout.Field field = layout.field(name);
        if (field.type() != expected)
            throw new IllegalArgumentException(name + tr(" и ", " and ") + field.type() + tr(", а не ", ", not ") + expected);
        if (index < 0 || index >= field.count())
            throw new IndexOutOfBoundsException(name + "[" + index + "]");
        return field.offset() + index * field.type().size;
    }

    public int u8(String name) { return littleEndianBytes.get(offsetOf(name, 0, TelemetryStructLayout.Type.U8)) & 0xFF; }
    public boolean bool(String name) { return u8(name) != 0; }
    public int i32(String name) { return littleEndianBytes.getInt(offsetOf(name, 0, TelemetryStructLayout.Type.I32)); }
    public long u32(String name) { return littleEndianBytes.getInt(offsetOf(name, 0, TelemetryStructLayout.Type.U32)) & 0xFFFFFFFFL; }
    public long i64(String name) { return littleEndianBytes.getLong(offsetOf(name, 0, TelemetryStructLayout.Type.I64)); }
    public long u64(String name) { return littleEndianBytes.getLong(offsetOf(name, 0, TelemetryStructLayout.Type.U64)); }
    public float f32(String name) { return littleEndianBytes.getFloat(offsetOf(name, 0, TelemetryStructLayout.Type.F32)); }
    public double f64(String name) { return littleEndianBytes.getDouble(offsetOf(name, 0, TelemetryStructLayout.Type.F64)); }

    public float f32(String name, int index) { return littleEndianBytes.getFloat(offsetOf(name, index, TelemetryStructLayout.Type.F32)); }
    public int u8(String name, int index) { return littleEndianBytes.get(offsetOf(name, index, TelemetryStructLayout.Type.U8)) & 0xFF; }

    public String utf8String(String name) {
        TelemetryStructLayout.Field field = layout.field(name);
        if (field.type() != TelemetryStructLayout.Type.U8)
            throw new IllegalArgumentException(name + tr(" не является текстом", " is not text"));
        int start = field.offset();
        int length = 0;
        while (length < field.count() && littleEndianBytes.get(start + length) != 0) length++;
        byte[] text = new byte[length];
        littleEndianBytes.get(start, text, 0, length);
        return new String(text, StandardCharsets.UTF_8);
    }
}
