package dev.southside.utils.compat;

import net.minecraft.SharedConstants;

/** Matches the known malformed entity-data packets from the NEL protocol path. */
public final class ViaFabricPlusCompatibility {
    private ViaFabricPlusCompatibility() {}

    /** Match only the reported truncated list or unknown entity-data type in NEL's protocol path. */
    public static boolean isMalformedEntityData(Throwable error) {
        if (!(error instanceof io.netty.handler.codec.DecoderException)) return false;
        boolean entityPacket = false, malformedList = false;
        Throwable cause = error;
        for (int depth = 0; cause != null && depth < 16; depth++, cause = cause.getCause()) {
            if (cause.getClass().getName().equals("com.viaversion.viaversion.exception.InformativeException")) {
                String message = cause.getMessage();
                entityPacket |= message != null && message.contains("Packet Type: SET_ENTITY_DATA,")
                        && message.contains("Client Protocol: " + SharedConstants.getCurrentVersion().name() + ",")
                        && message.contains("Server Protocol: 1.20.5-1.20.6,")
                        && message.contains("Type: Entity data list,");
            }
            if (cause instanceof IndexOutOfBoundsException) {
                boolean readingList = false, readingType = false;
                StackTraceElement[] frames = cause.getStackTrace();
                for (StackTraceElement frame : frames) {
                    if (frame.getClassName().equals("com.viaversion.viaversion.api.type.types.entitydata.EntityDataListType")
                            && frame.getMethodName().equals("read")) readingList = true;
                    if (frame.getClassName().equals("com.viaversion.viaversion.api.type.types.entitydata.EntityDataType")
                            && frame.getMethodName().equals("getType")) readingType = true;
                }
                boolean truncated = cause.getMessage() != null && cause.getMessage().contains("exceeds writerIndex");
                // The second report reads type 37 from a 31-entry registry. Match
                // the lookup that failed, without suppressing unrelated array errors.
                boolean unknownType = cause instanceof ArrayIndexOutOfBoundsException && readingType && frames.length != 0
                        && frames[0].getClassName().equals("com.viaversion.viaversion.api.minecraft.entitydata.types.AbstractEntityDataTypes")
                        && frames[0].getMethodName().equals("byId");
                malformedList |= readingList && (truncated || unknownType);
            }
        }
        return entityPacket && malformedList;
    }

}
