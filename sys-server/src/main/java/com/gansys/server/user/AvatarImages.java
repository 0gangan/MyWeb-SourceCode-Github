package com.gansys.server.user;

import com.gansys.server.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;

/** 头像图片的格式与大小校验；图片字节直接存 gansys.users.avatar。 */
public final class AvatarImages {

    public static final int MAX_BYTES = 10 * 1024 * 1024;
    private static final int MAX_DIMENSION = 8192;
    private static final MediaType WEBP = MediaType.parseMediaType("image/webp");

    private AvatarImages() {
    }

    public static byte[] read(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "请选择图片文件");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "图片不能超过 10 MB");
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "图片读取失败，请重试");
        }
        MediaType type = detectMediaType(data);
        if (type == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "仅支持 JPG / PNG / WebP / GIF 图片");
        }
        checkDimensions(data, type);
        return data;
    }

    /** 按文件头识别真实格式，不信任客户端传来的 Content-Type。 */
    public static MediaType detectMediaType(byte[] data) {
        if (data == null) {
            return null;
        }
        if (data.length >= 8 && (data[0] & 0xFF) == 0x89 && data[1] == 'P' && data[2] == 'N'
                && data[3] == 'G' && data[4] == 0x0D && data[5] == 0x0A && data[6] == 0x1A && data[7] == 0x0A) {
            return MediaType.IMAGE_PNG;
        }
        if (data.length >= 3 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8
                && (data[2] & 0xFF) == 0xFF) {
            return MediaType.IMAGE_JPEG;
        }
        if (data.length >= 6 && data[0] == 'G' && data[1] == 'I' && data[2] == 'F' && data[3] == '8'
                && (data[4] == '7' || data[4] == '9') && data[5] == 'a') {
            return MediaType.IMAGE_GIF;
        }
        if (data.length >= 12 && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return WEBP;
        }
        return null;
    }

    /** 只解析图片头读取尺寸，避免完整解码超大图片造成内存占用。 */
    private static void checkDimensions(byte[] data, MediaType type) {
        if (WEBP.equals(type)) {
            return;
        }
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            if (input == null) {
                throw invalidImage();
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw invalidImage();
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > MAX_DIMENSION || height > MAX_DIMENSION) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "图片尺寸过大（最大 8192 × 8192）");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw invalidImage();
        }
    }

    private static ApiException invalidImage() {
        return new ApiException(HttpStatus.BAD_REQUEST, "图片文件已损坏或格式不受支持");
    }
}
