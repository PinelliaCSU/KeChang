package com.kechang.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class FileProcessingServiceTest {

    private static final List<String> TTC_CANDIDATES = List.of(
            "C:/Windows/Fonts/msyh.ttc",
            "/usr/share/fonts/noto/NotoSansCJK-Regular.ttc"
    );

    @Test
    void loadsTtcFontAndWritesChineseAnnotation() throws Exception {
        Path fontPath = TTC_CANDIDATES.stream().map(Path::of).filter(Files::exists).findFirst().orElse(null);
        assumeTrue(fontPath != null, "当前环境没有可用的 TTC 中文字体，跳过字体回归测试");

        FileProcessingService service = new FileProcessingService(new ObjectMapper(), null);
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage());
            try (FileProcessingService.FontResource fontResource =
                         service.loadTextFont(document, List.of(fontPath.toString()))) {
                PDFont font = fontResource.getFont();
                assertThat(font.getName()).doesNotContainIgnoringCase("Helvetica");
                try (PDPageContentStream cs = new PDPageContentStream(document, document.getPage(0))) {
                    cs.beginText();
                    cs.setFont(font, 12);
                    cs.newLineAtOffset(50, 700);
                    cs.showText("中文批注 ABC 123");
                    cs.endText();
                }
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                document.save(out);
                assertThat(out.size()).isGreaterThan(500);
            }
        }
    }
}
