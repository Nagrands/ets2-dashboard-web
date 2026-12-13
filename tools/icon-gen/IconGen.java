import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class IconGen {

    static final double SVG_VIEWBOX_SIZE = 64.0;

    public static void main(String[] args) throws IOException {
        Path projectRoot = Path.of(args.length > 0 ? args[0] : ".");

        int[] tamanhos = {16, 20, 24, 32, 40, 48, 64, 128, 256};
        List<BufferedImage> imagens = new ArrayList<>();
        for (int s : tamanhos) imagens.add(speedometer(s, s <= 32));

        byte[] icon = icoWithBmpBelow256AndPngAt256(imagens);
        Files.write(projectRoot.resolve("packaging/app.ico"), icon);
        Files.write(projectRoot.resolve("html/images/app.ico"), icon);
        for (BufferedImage image : imagens) {
            if (image.getWidth() == 32) {
                ImageIO.write(image, "png", projectRoot.resolve("html/images/app-icon-32.png").toFile());
            }
        }
        ImageIO.write(speedometer(64, true), "png", projectRoot.resolve("src/main/resources/tray-icon.png").toFile());
        BufferedImage png128 = speedometer(128, false);
        ImageIO.write(png128, "png", projectRoot.resolve("src/main/resources/app-icon.png").toFile());
        ImageIO.write(png128, "png", projectRoot.resolve("html/images/app-icon.png").toFile());
        System.out.println("Icones gerados.");
    }

    static BufferedImage speedometer(int size, boolean small) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.scale(size / SVG_VIEWBOX_SIZE, size / SVG_VIEWBOX_SIZE);

        g.setPaint(new GradientPaint(0, 0, new Color(0x212631), 0, 64, new Color(0x06080e)));
        g.fill(new RoundRectangle2D.Double(0, 0, 64, 64, 38, 38));
        g.setColor(new Color(0x0b0d13));
        g.fill(new RoundRectangle2D.Double(1, 1, 62, 62, 36, 36));
        if (!small) {
            g.setColor(new Color(0x030509));
            g.fill(new RoundRectangle2D.Double(8, 11, 48, 47, 21, 21));
            g.setPaint(new GradientPaint(0, 9, new Color(0x333943), 0, 45, new Color(0x000205)));
            g.fill(new RoundRectangle2D.Double(9, 9, 46, 46, 20, 20));
            g.setPaint(new GradientPaint(0, 10, new Color(0x11151c), 0, 52, new Color(0x03090d)));
            g.fill(new RoundRectangle2D.Double(10, 10, 44, 44, 18, 18));
            g.setColor(new Color(0x031016));
            g.fill(new RoundRectangle2D.Double(13, 14, 38, 36, 14, 14));
        }
        g.translate(32, small ? 35 : 34);
        if (small) g.scale(1.43, 1.43);
        g.setPaint(new GradientPaint(0, -14, new Color(0x19ffdf), 0, 9, new Color(0x008393)));
        g.setStroke(new BasicStroke(small ? 3.6f : 2.45f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(-14, -14, 28, 28, 59, 155, Arc2D.OPEN));
        g.draw(new Arc2D.Double(-14, -14, 28, 28, -34, 62, Arc2D.OPEN));
        g.setStroke(new BasicStroke(1.55f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (size >= 24) {
            for (int angle : new int[]{180, 135, 90, 0}) {
                double x = Math.cos(Math.toRadians(angle)), y = -Math.sin(Math.toRadians(angle));
                g.draw(new Line2D.Double(x * 10.6, y * 10.6, x * 13, y * 13));
            }
        }
        g.setColor(new Color(0x00e3da));
        Path2D needle = new Path2D.Double();
        needle.moveTo(-1.5, -1.5);
        needle.lineTo(13, -13.6);
        needle.lineTo(1.5, 1.5);
        needle.closePath();
        g.fill(needle);
        g.fill(new Ellipse2D.Double(-3.4, -3.4, 6.8, 6.8));
        if (size >= 24) {
            g.setColor(new Color(0x051216));
            g.fill(new Ellipse2D.Double(-1.35, -1.35, 2.7, 2.7));
        }

        g.dispose();
        return img;
    }

    static byte[] icoWithBmpBelow256AndPngAt256(List<BufferedImage> imagens) throws IOException {
        List<byte[]> dados = new ArrayList<>();
        for (BufferedImage img : imagens) dados.add(img.getWidth() >= 256 ? png(img) : bmp32WithAlphaAndEmptyAndMask(img));

        int offset = 6 + 16 * imagens.size();
        int total = offset + dados.stream().mapToInt(d -> d.length).sum();
        ByteBuffer b = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN);
        b.putShort((short) 0).putShort((short) 1).putShort((short) imagens.size());
        for (int i = 0; i < imagens.size(); i++) {
            int s = imagens.get(i).getWidth();
            b.put((byte) (s >= 256 ? 0 : s)).put((byte) (s >= 256 ? 0 : s));
            b.put((byte) 0).put((byte) 0);
            b.putShort((short) 1).putShort((short) 32);
            b.putInt(dados.get(i).length).putInt(offset);
            offset += dados.get(i).length;
        }
        for (byte[] d : dados) b.put(d);
        return b.array();
    }

    static byte[] png(BufferedImage img) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    static byte[] bmp32WithAlphaAndEmptyAndMask(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        int maskRow = ((w + 31) / 32) * 4;
        ByteBuffer b = ByteBuffer.allocate(40 + w * h * 4 + maskRow * h).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(40).putInt(w).putInt(h * 2).putShort((short) 1).putShort((short) 32)
                .putInt(0).putInt(w * h * 4).putInt(0).putInt(0).putInt(0).putInt(0);
        for (int y = h - 1; y >= 0; y--) {
            for (int x = 0; x < w; x++) {
                int argb = img.getRGB(x, y);
                b.put((byte) argb).put((byte) (argb >> 8)).put((byte) (argb >> 16)).put((byte) (argb >>> 24));
            }
        }
        return b.array();
    }
}
