import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Draws the 640x360 TV launcher banner. Run: java tools/Banner.java <font.ttf> <out.png> */
public class Banner {
    public static void main(String[] a) throws Exception {
        int w = 640, h = 360;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(0x0B0B0B), w, h, new Color(0x3A0609)));
        g.fillRect(0, 0, w, h);
        Font base = Font.createFont(Font.TRUETYPE_FONT, new File(a[0]));
        Font big = base.deriveFont(Font.BOLD, 96f), small = base.deriveFont(Font.PLAIN, 34f);
        g.setFont(big);
        FontMetrics fm = g.getFontMetrics();
        String t = "TRAILERS";
        int tx = (w - fm.stringWidth(t)) / 2, ty = 200;
        g.setColor(new Color(0xE50914));
        fat(g, big, t, tx, ty, 9f);
        g.setFont(small);
        fm = g.getFontMetrics();
        String s = "Hindi  ·  English";
        g.setColor(new Color(255, 255, 255, 220));
        fat(g, small, s, (w - fm.stringWidth(s)) / 2, ty + 62, 1.6f);
        g.dispose();
        ImageIO.write(img, "png", new File(a[1]));
    }

    // Outfit is a variable font and AWT only sees its thinnest weight, so thicken it with a stroke.
    static void fat(Graphics2D g, Font f, String s, int x, int y, float stroke) {
        Shape sh = new java.awt.font.TextLayout(s, f, g.getFontRenderContext()).getOutline(
                java.awt.geom.AffineTransform.getTranslateInstance(x, y));
        g.fill(sh);
        g.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(sh);
    }
}
