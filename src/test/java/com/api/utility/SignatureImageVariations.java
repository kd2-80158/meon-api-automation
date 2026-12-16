package com.api.utility;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** Deterministic QA fixtures; originals are never modified. */
public final class SignatureImageVariations {
    private SignatureImageVariations() { }

    public static File create(File source, String kind, Path destination) throws IOException {
        BufferedImage input = ImageIO.read(source);
        if (input == null) throw new IOException("Unreadable source image: " + source.getName());
        BufferedImage image = new BufferedImage(input.getWidth(), input.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D canvas = image.createGraphics();
        canvas.setColor(Color.WHITE); canvas.fillRect(0, 0, image.getWidth(), image.getHeight());
        canvas.drawImage(input, 0, 0, null); canvas.dispose();
        BufferedImage result;
        switch (kind) {
            case "ROTATE_15": result = rotate(image, 15); break;
            case "ROTATE_90": result = rotate(image, 90); break;
            case "DIM_LIGHT": result = lighting(image, 0.65); break;
            case "BRIGHT_LIGHT": result = lighting(image, 1.20); break;
            case "CROP_BACKGROUND": result = cropBackground(image); break;
            default: throw new IllegalArgumentException("Unsupported image variation: " + kind);
        }
        Files.createDirectories(destination.getParent());
        if (!ImageIO.write(result, "png", destination.toFile())) throw new IOException("PNG encoder unavailable");
        return destination.toFile();
    }

    private static BufferedImage rotate(BufferedImage image, double degrees) {
        double radians = Math.toRadians(degrees), sin = Math.abs(Math.sin(radians)), cos = Math.abs(Math.cos(radians));
        int width = (int)Math.ceil(image.getWidth()*cos + image.getHeight()*sin);
        int height = (int)Math.ceil(image.getHeight()*cos + image.getWidth()*sin);
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics(); g.setColor(Color.WHITE); g.fillRect(0, 0, width, height);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.translate(width/2.0, height/2.0); g.rotate(radians);
        g.translate(-image.getWidth()/2.0, -image.getHeight()/2.0); g.drawImage(image, 0, 0, null); g.dispose();
        return result;
    }

    private static BufferedImage lighting(BufferedImage image, double factor) {
        BufferedImage result = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        for (int y=0; y<image.getHeight(); y++) for (int x=0; x<image.getWidth(); x++) {
            int rgb=image.getRGB(x,y);
            int r=Math.min(255,(int)Math.round(((rgb>>16)&255)*factor));
            int g=Math.min(255,(int)Math.round(((rgb>>8)&255)*factor));
            int b=Math.min(255,(int)Math.round((rgb&255)*factor));
            result.setRGB(x,y,(r<<16)|(g<<8)|b);
        }
        return result;
    }

    /** Trim up to 5% from each edge while protecting every dark foreground pixel. */
    private static BufferedImage cropBackground(BufferedImage image) {
        int w=image.getWidth(), h=image.getHeight(), minX=w, minY=h, maxX=-1, maxY=-1;
        for (int y=0;y<h;y++) for(int x=0;x<w;x++) {
            int rgb=image.getRGB(x,y); double luminance=.2126*((rgb>>16)&255)+.7152*((rgb>>8)&255)+.0722*(rgb&255);
            if(luminance<110) {minX=Math.min(minX,x);minY=Math.min(minY,y);maxX=Math.max(maxX,x);maxY=Math.max(maxY,y);}
        }
        if(maxX<0) throw new IllegalArgumentException("No dark foreground found for safe crop");
        int left=Math.min(w/20,Math.max(0,minX-2)), top=Math.min(h/20,Math.max(0,minY-2));
        int right=Math.min(w/20,Math.max(0,w-maxX-3)), bottom=Math.min(h/20,Math.max(0,h-maxY-3));
        if(left+right+top+bottom==0) throw new IllegalArgumentException("No background margin can be safely cropped");
        return image.getSubimage(left,top,w-left-right,h-top-bottom);
    }
}
