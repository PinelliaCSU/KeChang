package com.kechang.util;

import com.kechang.common.BusinessException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

public final class UploadValidator {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv",
            "png", "jpg", "jpeg", "gif", "bmp", "webp",
            "mp3", "wav", "m4a", "aac", "ogg",
            "mp4", "webm", "mov", "m4v",
            "zip"
    );

    private static final Set<String> DANGEROUS_MIME_HINTS = Set.of(
            "x-msdownload", "x-dosexec", "x-executable", "x-sh", "x-shellscript",
            "application/java-archive", "x-elf", "vnd.microsoft.portable-executable"
    );

    private static final int MAX_FILE_NAME_BYTES = 180;

    private UploadValidator() {
    }

    public static void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw BusinessException.badRequest("上传文件不能为空");
        }
        if (file.getSize() > 100 * 1024 * 1024) {
            throw BusinessException.badRequest("上传文件不能超过100MB");
        }
        String name = file.getOriginalFilename();
        if (name != null && name.getBytes(StandardCharsets.UTF_8).length > MAX_FILE_NAME_BYTES) {
            throw BusinessException.badRequest("文件名过长，请缩短到180字节以内");
        }
        String extension = getExtension(name);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw BusinessException.badRequest("不支持的文件类型：" + (extension.isBlank() ? "未知格式" : extension));
        }
        String contentType = file.getContentType();
        if (contentType == null || contentType.isBlank() || contentType.equalsIgnoreCase("application/octet-stream")) {
            throw BusinessException.badRequest("无法识别的文件MIME类型");
        }
        String lowerMime = contentType.toLowerCase(Locale.ROOT);
        if (DANGEROUS_MIME_HINTS.stream().anyMatch(lowerMime::contains)) {
            throw BusinessException.badRequest("不允许上传可执行文件");
        }
        try (InputStream in = file.getInputStream()) {
            byte[] header = in.readNBytes(16);
            if (!hasMatchingMagic(extension, header)) {
                throw BusinessException.badRequest("文件内容与扩展名不匹配");
            }
        } catch (IOException e) {
            throw new BusinessException(400, "无法读取上传文件");
        }
    }

    private static String getExtension(String name) {
        if (name == null) return "";
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
    }

    private static boolean hasMatchingMagic(String extension, byte[] data) {
        int length = data.length;
        if (length == 0) return false;
        if ("pdf".equals(extension)) return startsWith(data, "%PDF");
        if ("png".equals(extension)) return length >= 8
                && (data[0] & 0xff) == 0x89 && data[1] == 0x50 && data[2] == 0x4e && data[3] == 0x47;
        if ("jpg".equals(extension) || "jpeg".equals(extension)) return length >= 3
                && (data[0] & 0xff) == 0xff && (data[1] & 0xff) == 0xd8 && (data[2] & 0xff) == 0xff;
        if ("gif".equals(extension)) return startsWith(data, "GIF8");
        if ("zip".equals(extension) || "docx".equals(extension) || "xlsx".equals(extension) || "pptx".equals(extension)) {
            return length >= 4 && data[0] == 0x50 && data[1] == 0x4b
                    && (data[2] == 0x03 || data[2] == 0x05 || data[2] == 0x07);
        }
        if ("doc".equals(extension) || "xls".equals(extension) || "ppt".equals(extension)) {
            return ole2Header(data);
        }
        if ("bmp".equals(extension)) return length >= 2 && data[0] == 0x42 && data[1] == 0x4d;
        if ("webp".equals(extension)) return length >= 12
                && startsWith(data, "RIFF") && asciiAt(data, 8, 4).equals("WEBP");
        if ("mp4".equals(extension) || "m4a".equals(extension) || "m4v".equals(extension) || "mov".equals(extension)) {
            return length >= 12 && asciiAt(data, 4, 4).equals("ftyp");
        }
        if ("webm".equals(extension)) return length >= 4
                && (data[0] & 0xff) == 0x1a && (data[1] & 0xff) == 0x45
                && (data[2] & 0xff) == 0xdf && (data[3] & 0xff) == 0xa3;
        if ("ogg".equals(extension)) return startsWith(data, "OggS");
        if ("wav".equals(extension)) return length >= 12
                && startsWith(data, "RIFF") && asciiAt(data, 8, 4).equals("WAVE");
        if ("mp3".equals(extension)) {
            if (startsWith(data, "ID3")) return true;
            return length >= 2 && (data[0] & 0xff) == 0xff && (data[1] & 0xe0) == 0xe0;
        }
        if ("aac".equals(extension)) return length >= 2
                && (data[0] & 0xff) == 0xff && (data[1] & 0xf0) == 0xf0;
        if ("txt".equals(extension) || "md".equals(extension) || "csv".equals(extension)) {
            return isProbablyText(data);
        }
        return false;
    }

    private static boolean ole2Header(byte[] data) {
        if (data.length < 8) return false;
        int[] expected = {0xd0, 0xcf, 0x11, 0xe0, 0xa1, 0xb1, 0x1a, 0xe1};
        for (int i = 0; i < expected.length; i++) {
            if ((data[i] & 0xff) != expected[i]) return false;
        }
        return true;
    }

    private static boolean isProbablyText(byte[] data) {
        if (startsWith(data, "MZ") || startsWith(data, "\u007fELF") || startsWith(data, "PK")) {
            return false;
        }
        for (byte b : data) {
            int value = b & 0xff;
            if (value == 0 || value == 0x7f) return false;
        }
        return true;
    }

    private static boolean startsWith(byte[] data, String text) {
        byte[] expected = text.getBytes(StandardCharsets.US_ASCII);
        if (data.length < expected.length) return false;
        for (int i = 0; i < expected.length; i++) {
            if (data[i] != expected[i]) return false;
        }
        return true;
    }

    private static String asciiAt(byte[] data, int offset, int length) {
        if (data.length < offset + length) return "";
        return new String(data, offset, length, StandardCharsets.US_ASCII);
    }
}
