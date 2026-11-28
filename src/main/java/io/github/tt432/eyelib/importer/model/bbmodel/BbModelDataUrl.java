package io.github.tt432.eyelib.importer.model.bbmodel;

import io.github.tt432.eyelib.importer.model.importer.ModelImportException;

import java.util.Base64;
import java.util.Locale;

/** 解析 fork 资产使用的 Base64 data URL。 */
final class BbModelDataUrl {
    private BbModelDataUrl() {
    }

    record DecodedData(String mediaType, byte[] bytes) {
        DecodedData {
            bytes = bytes.clone();
        }

        @Override
        public byte[] bytes() {
            return bytes.clone();
        }

        String extension(String fallback) {
            return switch (mediaType.toLowerCase(Locale.ROOT)) {
                case "audio/ogg" -> "ogg";
                case "audio/wav", "audio/x-wav", "audio/wave" -> "wav";
                case "audio/mpeg", "audio/mp3" -> "mp3";
                case "image/png" -> "png";
                default -> fallback;
            };
        }
    }

    static DecodedData decode(String value, String assetDescription) throws ModelImportException {
        int comma = value.indexOf(',');
        if (!value.startsWith("data:") || comma < 0) {
            throw new ModelImportException(assetDescription + " 不是有效的 data URL");
        }
        String metadata = value.substring(5, comma);
        if (!metadata.toLowerCase(Locale.ROOT).endsWith(";base64")) {
            throw new ModelImportException(assetDescription + " 必须使用 Base64 data URL");
        }
        String mediaType = metadata.substring(0, metadata.length() - ";base64".length());
        if (mediaType.isBlank()) {
            throw new ModelImportException(assetDescription + " 缺少 MIME 类型");
        }
        try {
            return new DecodedData(mediaType, Base64.getDecoder().decode(value.substring(comma + 1)));
        } catch (IllegalArgumentException exception) {
            throw new ModelImportException(assetDescription + " 的 Base64 内容无效", exception);
        }
    }
}
