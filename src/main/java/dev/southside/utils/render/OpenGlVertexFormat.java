package dev.southside.utils.render;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import org.lwjgl.opengl.GL30C;

/** Applies Minecraft's real vertex layout to the custom shader VAOs. */
public final class OpenGlVertexFormat {
    private OpenGlVertexFormat() {}
    public static void setup(VertexFormat format) {
        int index = 0;
        for (VertexFormatElement element : format.getElements()) {
            int type = switch(element.type()) {
                case FLOAT -> GL30C.GL_FLOAT;
                case BYTE -> GL30C.GL_BYTE;
                case UBYTE -> GL30C.GL_UNSIGNED_BYTE;
                case SHORT -> GL30C.GL_SHORT;
                case USHORT -> GL30C.GL_UNSIGNED_SHORT;
                case INT -> GL30C.GL_INT;
                case UINT -> GL30C.GL_UNSIGNED_INT;
            };
            GL30C.glEnableVertexAttribArray(index);
            if (element.usage() == VertexFormatElement.Usage.UV && element.type() != VertexFormatElement.Type.FLOAT) {
                GL30C.glVertexAttribIPointer(index, element.count(), type, format.getVertexSize(), format.getOffset(element));
            } else {
                boolean normalized = element.usage() == VertexFormatElement.Usage.COLOR || element.usage() == VertexFormatElement.Usage.NORMAL;
                GL30C.glVertexAttribPointer(index, element.count(), type, normalized, format.getVertexSize(), format.getOffset(element));
            }
            index++;
        }
    }
}
