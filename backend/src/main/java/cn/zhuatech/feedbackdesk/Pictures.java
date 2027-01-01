package cn.zhuatech.feedbackdesk;

import java.awt.image.BufferedImage;
import java.io.*;
import java.util.Base64;
import javax.imageio.*;
import javax.imageio.stream.MemoryCacheImageInputStream;

final class Pictures {
  static byte[] clean(String raw) {
    if (raw == null || raw.isEmpty()) return null;
    if (raw.length() > 2796204) throw new Problem("图片不能超过 2 MB");
    if (raw.length() == 2796204 && !raw.endsWith("=")) throw new Problem("图片不能超过 2 MB");
    try (var stream =
        new MemoryCacheImageInputStream(
            new ByteArrayInputStream(Base64.getDecoder().decode(raw)))) {
      var readers = ImageIO.getImageReaders(stream);
      if (!readers.hasNext()) throw new Problem("请选择 PNG 或 JPEG 图片");
      var reader = readers.next();
      try {
        String fmt = reader.getFormatName();
        if (!fmt.matches("(?i)png|jpeg")) throw new Problem("仅支持 PNG 和 JPEG");
        reader.setInput(stream, true, true);
        int w = reader.getWidth(0), h = reader.getHeight(0);
        if (w > 4096 || h > 4096 || (long) w * h > 8000000)
          throw new Problem("图片边长上限 4096，总像素上限 800 万");
        var rgb = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        var g = rgb.createGraphics();
        try {
          g.drawImage(reader.read(0), 0, 0, java.awt.Color.WHITE, null);
        } finally {
          g.dispose();
        }
        var out = new ByteArrayOutputStream();
        ImageIO.write(rgb, "jpg", out);
        return out.toByteArray();
      } finally {
        reader.dispose();
      }
    } catch (IOException | IllegalArgumentException e) {
      throw new Problem("无法读取图片");
    }
  }
}
