package com.pentefino.document;
import org.apache.pdfbox.Loader; import org.apache.pdfbox.text.PDFTextStripper; import org.springframework.beans.factory.annotation.Value; import org.springframework.stereotype.Component;
import java.io.*; import java.nio.file.*; import java.security.*; import java.util.HexFormat;
@Component
public class PdfInspector {
    public record Result(long size,String sha256,int pages,String text){}
    private final long maxBytes;private final int maxPages;private final int maxChars;
    public PdfInspector(@Value("${app.audit.max-file-bytes}")long maxBytes,@Value("${app.audit.max-pages}")int maxPages,@Value("${app.audit.max-extracted-chars}")int maxChars){this.maxBytes=maxBytes;this.maxPages=maxPages;this.maxChars=maxChars;}
    public Result inspect(Path path)throws IOException{
        long size=Files.size(path);if(size<=0||size>maxBytes)throw new IllegalArgumentException("PDF excede o limite de 20 MB");
        byte[] header=new byte[5];try(var in=Files.newInputStream(path)){if(in.read(header)!=5||!new String(header,java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-"))throw new IllegalArgumentException("Arquivo não é um PDF válido");}
        try(var pdf=Loader.loadPDF(path.toFile())){if(pdf.isEncrypted())throw new IllegalArgumentException("PDF protegido por senha não é aceito");int pages=pdf.getNumberOfPages();if(pages<1||pages>maxPages)throw new IllegalArgumentException("PDF deve possuir entre 1 e 200 páginas");String text=new PDFTextStripper().getText(pdf);if(text==null||text.strip().length()<50)throw new IllegalArgumentException("PDF não possui texto suficiente; OCR ainda não é suportado");if(text.length()>maxChars)throw new IllegalArgumentException("PDF possui texto acima do limite");return new Result(size,sha256(path),pages,text);}
    }
    private String sha256(Path path)throws IOException{try(var in=Files.newInputStream(path)){var d=MessageDigest.getInstance("SHA-256");in.transferTo(new OutputStream(){public void write(int b){d.update((byte)b);}public void write(byte[]b,int o,int l){d.update(b,o,l);}});return HexFormat.of().formatHex(d.digest());}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}

    public String extractText(InputStream in) throws IOException {
        try (var pdf = Loader.loadPDF(in.readAllBytes())) { return new PDFTextStripper().getText(pdf); }
    }
}
