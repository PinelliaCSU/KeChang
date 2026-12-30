package com.kechang.util;

import com.kechang.common.BusinessException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Locale;
import java.util.Set;

public final class UploadValidator {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt",
            "png", "jpg", "jpeg", "gif", "bmp", "webp", "mp4", "zip"
    );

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
        String extension = getExtension(name);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw BusinessException.badRequest("不支持的文件类型：" + (extension.isBlank() ? "未知格式" : extension));
        }
        String contentType = file.getContentType();
        if (contentType == null || contentType.equalsIgnoreCase("application/octet-stream")) {
            throw BusinessException.badRequest("无法识别的文件MIME类型");
        }
        try {
            byte[] header = file.getBytes();
            int length = Math.min(header.length, 16);
            if (!hasMatchingMagic(extension, header, length)) {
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

    private static boolean hasMatchingMagic(String extension, byte[] data, int length) {
        if (length == 0) return false;
        if ("pdf".equals(extension)) return startsWith(data, length, "%PDF");
        if (Set.of("png").contains(extension)) return length >= 8
                && data[0] == -119 && data[1] == 80 && data[2] == 78 && data[3] == 71;
        if (Set.of("jpg", "jpeg").contains(extension)) return length >= 3
                && (data[0] & 0xff) == 0xff && (data[1] & 0xff) == 0xd8 && (data[2] & 0xff) == 0xff;
        if (Set.of("gif").contains(extension)) return startsWith(data, length, "GIF");
        if (Set.of("zip", "docx", "xlsx", "pptx").contains(extension)) {
            return length >= 4 && (data[0] & 0xff) == 0x50 && (data[1] & 0xff) == 0x4b;
        }
        if ("bmp".equals(extension)) return length >= 2 && data[0] == 66 && data[1] == 77;
        if ("webp".equals(extension)) return length >= 12
                && startsWith(data, length, "RIFF") && new String(data, 8, 4).equals("WEBP");
        if ("mp4".equals(extension)) return length >= 12
                && new String(data, 4, 4).equals("ftyp");
        return true;
    }

    private static boolean startsWith(byte[] data, int length, String text) {
        byte[] expected = text.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        if (length < expected.length) return false;
        for (int i = 0; i < expected.length; i++) {
            if (data[i] != expected[i]) return false;
        }
        return true;
    }
}
