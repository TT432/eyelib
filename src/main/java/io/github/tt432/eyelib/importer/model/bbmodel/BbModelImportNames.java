package io.github.tt432.eyelib.importer.model.bbmodel;

import io.github.tt432.eyelib.importer.model.importer.ModelImportException;

import java.nio.charset.StandardCharsets;

/** .bbmodel 导入资源的统一命名规则。 */
public final class BbModelImportNames {
    private BbModelImportNames() {
    }

    public static String requirePrefix(BBModel source) throws ModelImportException {
        String prefix = source.name().trim();
        if (prefix.isEmpty()) {
            throw new ModelImportException(".bbmodel 顶层 name 不能为空；全资源导入需要使用它作为前缀");
        }
        return prefix;
    }

    public static String qualify(String prefix, String originalName) {
        return originalName.isBlank() ? prefix : prefix + "." + originalName;
    }

    public static String textureKey(String prefix, String category, String assetName) {
        return "eyelib:textures/bbmodel/" + escapeResourceSegment(prefix) + "/"
                + escapeResourceSegment(category) + "/" + escapeResourceSegment(assetName) + ".png";
    }

    public static String textureReference(String textureKey) {
        return textureKey.endsWith(".png") ? textureKey.substring(0, textureKey.length() - 4) : textureKey;
    }

    public static String soundId(String prefix, String assetName) {
        return qualify(escapeResourceSegment(prefix), escapeResourceSegment(assetName));
    }

    public static String soundPath(String prefix, String assetName) {
        return "bbmodel/" + escapeResourceSegment(prefix) + "/" + escapeResourceSegment(assetName);
    }

    /**
     * ResourceLocation 路径的可逆转义：小写字母、数字、点、连字符和下划线原样保留；
     * 其余 UTF-8 字节写成 _xhh，字面 _x 中的下划线写成 _x5f，避免转义序列碰撞。
     */
    public static String escapeResourceSegment(String value) {
        if (value.isEmpty()) {
            return "_x";
        }
        StringBuilder result = new StringBuilder(value.length());
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        for (int index = 0; index < bytes.length; index++) {
            int current = bytes[index] & 0xFF;
            if (current >= 'a' && current <= 'z'
                    || current >= '0' && current <= '9'
                    || current == '.'
                    || current == '-'
                    || current == '_') {
                if (current == '_' && index + 1 < bytes.length && bytes[index + 1] == 'x') {
                    result.append("_x5f");
                } else {
                    result.append((char) current);
                }
            } else {
                result.append("_x");
                if (current < 0x10) {
                    result.append('0');
                }
                result.append(Integer.toHexString(current));
            }
        }
        return result.toString();
    }
}
