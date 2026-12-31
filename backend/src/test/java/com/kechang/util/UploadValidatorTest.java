package com.kechang.util;

import com.kechang.common.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UploadValidatorTest {

    @Test
    void rejectsExecutableExtensionAndExecutableMime() {
        MockMultipartFile exe = new MockMultipartFile("file", "virus.exe",
                "application/x-msdownload", new byte[]{0x4d, 0x5a, 0x00, 0x01});
        assertThatThrownBy(() -> UploadValidator.validate(exe))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不支持的文件类型");
    }

    @Test
    void rejectsExecutableRenamedAsTextByMagicInspection() {
        MockMultipartFile disguised = new MockMultipartFile("file", "notes.txt",
                "text/plain", "MZ\u0090\u0000\u0003".getBytes(StandardCharsets.ISO_8859_1));
        assertThatThrownBy(() -> UploadValidator.validate(disguised))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("文件内容与扩展名不匹配");
    }

    @Test
    void rejectsFakePdfAndFakeLegacyOffice() {
        MockMultipartFile fakePdf = new MockMultipartFile("file", "fake.pdf",
                "application/pdf", "not a pdf".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> UploadValidator.validate(fakePdf))
                .isInstanceOf(BusinessException.class);

        MockMultipartFile fakeDoc = new MockMultipartFile("file", "fake.doc",
                "application/msword", "plain text".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> UploadValidator.validate(fakeDoc))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void acceptsValidPdfTextDocxAndLongLegitimateMedia() {
        MockMultipartFile pdf = new MockMultipartFile("file", "slides.pdf",
                "application/pdf", "%PDF-1.7\n...".getBytes(StandardCharsets.US_ASCII));
        assertThatCode(() -> UploadValidator.validate(pdf)).doesNotThrowAnyException();

        MockMultipartFile txt = new MockMultipartFile("file", "notes.txt",
                "text/plain", "hello world".getBytes(StandardCharsets.UTF_8));
        assertThatCode(() -> UploadValidator.validate(txt)).doesNotThrowAnyException();

        MockMultipartFile docx = new MockMultipartFile("file", "report.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                new byte[]{0x50, 0x4b, 0x03, 0x04, 0x00});
        assertThatCode(() -> UploadValidator.validate(docx)).doesNotThrowAnyException();

        MockMultipartFile mp3 = new MockMultipartFile("file", "audio.mp3", "audio/mpeg",
                new byte[]{0x49, 0x44, 0x33, 0x03, 0x00});
        assertThatCode(() -> UploadValidator.validate(mp3)).doesNotThrowAnyException();
    }

    @Test
    void rejectsOverlongFilenameWithBadRequestInsteadOfDatabaseError() {
        String longName = "a".repeat(251) + ".pdf";
        MockMultipartFile file = new MockMultipartFile("file", longName,
                "application/pdf", "%PDF-1.7".getBytes(StandardCharsets.US_ASCII));
        assertThatThrownBy(() -> UploadValidator.validate(file))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("文件名过长");
    }

    @Test
    void rejectsEmptyFileAndOctetStream() {
        MockMultipartFile empty = new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]);
        assertThatThrownBy(() -> UploadValidator.validate(empty))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不能为空");

        MockMultipartFile octet = new MockMultipartFile("file", "a.pdf",
                "application/octet-stream", "%PDF-1.7".getBytes(StandardCharsets.US_ASCII));
        assertThatThrownBy(() -> UploadValidator.validate(octet))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("MIME");
    }
}
