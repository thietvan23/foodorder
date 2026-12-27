package com.haui.FoodApp.service;

import com.cloudinary.Cloudinary;
import com.haui.FoodApp.config.CloudinaryConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class CloudinaryService {
    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final long MAX_PIXELS = 16_000_000L;
    private static final Pattern PUBLIC_ID = Pattern.compile("khaddo/(profile|menus)/[a-f0-9-]{36}");

    private final Cloudinary cloudinary;
    private final CloudinaryConfig config;

    public String upload(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng chọn ảnh cần tải lên");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Ảnh không được vượt quá 5 MB");
        }
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Không đọc được tệp ảnh");
        }
        validateImage(content);
        if (!StringUtils.hasText(config.getCloudName()) || !StringUtils.hasText(config.getApiKey())
                || !StringUtils.hasText(config.getApiSecret())) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Chưa cấu hình Cloudinary");
        }
        String publicId = "khaddo/" + folder + "/" + UUID.randomUUID();
        try {
            Map result = cloudinary.uploader().upload(content, Map.of(
                    "public_id", publicId, "overwrite", false, "resource_type", "image"));
            Object url = result.get("secure_url");
            if (!(url instanceof String value) || value.length() > 255) {
                deletePublicId(publicId);
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Cloudinary trả URL ảnh không hợp lệ");
            }
            return value;
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (Exception exception) {
            log.warn("Không thể tải ảnh lên Cloudinary, loại lỗi={}", exception.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Dịch vụ lưu trữ ảnh chưa khả dụng");
        }
    }

    public void delete(String imageUrl) {
        if (!StringUtils.hasText(imageUrl) || !StringUtils.hasText(config.getCloudName())) return;
        try {
            java.net.URI uri = java.net.URI.create(imageUrl);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || !((config.getCloudName() + ".res.cloudinary.com")
                    .equalsIgnoreCase(uri.getHost()))) return;
            String path = uri.getPath();
            int upload = path.indexOf("/image/upload/");
            if (upload < 0) return;
            String tail = path.substring(upload + "/image/upload/".length());
            tail = tail.replaceFirst("^v[0-9]+/", "");
            int dot = tail.lastIndexOf('.');
            String publicId = dot > tail.lastIndexOf('/') ? tail.substring(0, dot) : tail;
            if (PUBLIC_ID.matcher(publicId).matches()) deletePublicId(publicId);
        } catch (RuntimeException exception) {
            log.warn("Không thể phân tích URL ảnh Cloudinary để dọn ảnh, loại lỗi={}", exception.getClass().getSimpleName());
        }
    }

    private void deletePublicId(String publicId) {
        try {
            cloudinary.uploader().destroy(publicId, Map.of("resource_type", "image", "invalidate", true));
        } catch (Exception exception) {
            log.warn("Không thể dọn ảnh Cloudinary, loại lỗi={}", exception.getClass().getSimpleName());
        }
    }

    private void validateImage(byte[] content) {
        try (MemoryCacheImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(content))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IOException("Không nhận diện được ảnh");
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("jpeg") && !format.equals("png") && !format.equals("webp")) throw new IOException("Định dạng không hỗ trợ");
                reader.setInput(input, true, true);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Ảnh vượt quá 16 triệu điểm ảnh");
                }
                reader.read(0).flush();
            } finally {
                reader.dispose();
            }
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (IOException | RuntimeException exception) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Chỉ chấp nhận ảnh JPEG, PNG hoặc WebP hợp lệ");
        }
    }
}
