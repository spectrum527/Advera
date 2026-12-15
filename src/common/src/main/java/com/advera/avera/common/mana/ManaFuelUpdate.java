package com.advera.avera.common.mana;

import java.io.*;

/** Self-contained display snapshot for one open menu. No global client registry is replaced. */
public record ManaFuelUpdate(int menuId, ManaGeneratorFuel fuel) {
    /** Upper bound for this optional clientbound message. */
    public static final int MAX_BYTES = 32768;

    /** Encodes the server's stable ID and fuel fields. Oversized custom data falls back to mode. */
    public byte[] encode() {
        try {
            var bytes = new ByteArrayOutputStream();
            var out = new DataOutputStream(bytes);
            out.writeInt(menuId);
            out.writeBoolean(fuel != null);
            if (fuel != null) {
                out.writeUTF(fuel.id());
                out.writeUTF(fuel.fluidA());
                out.writeInt(fuel.rateA());
                out.writeUTF(fuel.isDualFluid() ? fuel.fluidB() : "");
                out.writeInt(fuel.rateB());
                out.writeInt(fuel.fePerTick());
                out.writeUTF(fuel.displayKey());
                out.writeUTF(fuel.requiredMod() == null ? "" : fuel.requiredMod());
                if (bytes.size() > MAX_BYTES) return new ManaFuelUpdate(menuId, null).encode();
            }
            return bytes.toByteArray();
        } catch (UTFDataFormatException oversized) {
            return new ManaFuelUpdate(menuId, null).encode();
        } catch (IOException impossible) {
            throw new UncheckedIOException(impossible);
        }
    }

    /** Decodes just one bounded message, rejecting truncated or trailing data. */
    public static ManaFuelUpdate decode(byte[] data) {
        if (data.length > MAX_BYTES) throw new IllegalArgumentException("Oversized fuel update");
        try {
            var in = new DataInputStream(new ByteArrayInputStream(data));
            int id = in.readInt();
            var fuel =
                    in.readBoolean()
                            ? new ManaGeneratorFuel(
                                    in.readUTF(),
                                    in.readUTF(),
                                    in.readInt(),
                                    in.readUTF(),
                                    in.readInt(),
                                    in.readInt(),
                                    in.readUTF(),
                                    in.readUTF())
                            : null;
            if (in.available() != 0) throw new IllegalArgumentException("Trailing fuel data");
            return new ManaFuelUpdate(id, fuel);
        } catch (IOException e) {
            throw new IllegalArgumentException("Invalid fuel update", e);
        }
    }
}
