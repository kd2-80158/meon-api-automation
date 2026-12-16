package com.api.utility;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Builds reusable positive and negative files without changing the supplied originals. */
public final class SignatureVerificationFixtures {
    private File candidate, reference, blank, tiny, corrupt, text, oversized, pdf;
    public SignatureVerificationFixtures() throws Exception {
        candidate=new File(System.getProperty("signature.candidate","/Users/saurabhchhimwal/Desktop/meon_screenshots/SIGNAtureSaurabh.jpeg"));
        reference=new File(System.getProperty("signature.reference","/Users/saurabhchhimwal/Downloads/signature-saurabh.png"));
        if(!candidate.isFile() || !reference.isFile()) throw new IllegalStateException("Signature input fixture unavailable");
        Path dir=Paths.get("target/signature-verification-evidence/fixtures"); Files.createDirectories(dir);
        blank=solid(dir.resolve("blank.png"),400,160); tiny=solid(dir.resolve("tiny.png"),1,1);
        corrupt=dir.resolve("empty.jpg").toFile(); Files.write(corrupt.toPath(),new byte[0]);
        text=dir.resolve("non-image.png").toFile(); Files.writeString(text.toPath(),"QA fixture: not image bytes");
        // Valid, uncompressed BMP is intentionally not used: size and supported format must be isolated.
        oversized=dir.resolve("oversized.png").toFile();
        BufferedImage image=new BufferedImage(2100,1800,BufferedImage.TYPE_INT_RGB); Random random=new Random(19);
        for(int y=0;y<1800;y++)for(int x=0;x<2100;x++)image.setRGB(x,y,random.nextInt(0x1000000));
        ImageIO.write(image,"png",oversized);
        pdf=signaturePdf(dir.resolve("signature.pdf"));
    }
    public File getCandidate() { return candidate; }
    public File getReference() { return reference; }
    public File getBlank() { return blank; }
    public File getTiny() { return tiny; }
    public File getCorrupt() { return corrupt; }
    public File getText() { return text; }
    public File getOversized() { return oversized; }
    public File getPdf() { return pdf; }
    private File solid(Path p,int w,int h)throws Exception{BufferedImage b=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB); java.awt.Graphics2D g=b.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,w,h);g.dispose();ImageIO.write(b,"png",p.toFile());return p.toFile();}
    private File signaturePdf(Path path)throws Exception {
        BufferedImage img=ImageIO.read(candidate);ByteArrayOutputStream jpeg=new ByteArrayOutputStream();ImageIO.write(img,"jpeg",jpeg);
        ByteArrayOutputStream out=new ByteArrayOutputStream();List<Integer> offsets=new ArrayList<>();out.write("%PDF-1.4\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        byte[] content="q 450 0 0 600 0 0 cm /Im0 Do Q".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        String[] objects={"<< /Type /Catalog /Pages 2 0 R >>","<< /Type /Pages /Kids [3 0 R] /Count 1 >>","<< /Type /Page /Parent 2 0 R /MediaBox [0 0 450 600] /Resources << /XObject << /Im0 4 0 R >> >> /Contents 5 0 R >>"};
        for(int i=0;i<5;i++){offsets.add(out.size());out.write(((i+1)+" 0 obj\n").getBytes());
            if(i<3)out.write(objects[i].getBytes());
            else if(i==3){out.write(("<< /Type /XObject /Subtype /Image /Width "+img.getWidth()+" /Height "+img.getHeight()+" /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length "+jpeg.size()+" >>\nstream\n").getBytes());out.write(jpeg.toByteArray());out.write("\nendstream".getBytes());}
            else {out.write(("<< /Length "+content.length+" >>\nstream\n").getBytes());out.write(content);out.write("\nendstream".getBytes());}out.write("\nendobj\n".getBytes());
        }int start=out.size();out.write("xref\n0 6\n0000000000 65535 f \n".getBytes());for(int offset:offsets)out.write(String.format(java.util.Locale.ROOT,"%010d 00000 n \n",offset).getBytes());out.write(("trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n"+start+"\n%%EOF").getBytes());Files.write(path,out.toByteArray());return path.toFile();
    }
}
