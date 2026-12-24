package com.haui.FoodApp.auth_users.service;

import com.haui.FoodApp.config.AwsS3Config;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class AwsS3ServiceImpl implements AwsS3Service {

    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final long MAX_PIXELS = 16_000_000L;
    private static final Pattern PROFILE_KEY = Pattern.compile(
            "profile/[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}\\.(jpeg|png|webp)");

    private final AwsS3Config config;
    private final ObjectProvider<S3Client> clientProvider;

    @Override
    public String uploadProfileImage(MultipartFile imageFile) {
        if (imageFile.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Ảnh đại diện không được vượt quá 5 MB");
        }

        byte[] content;
        try {
            content = imageFile.getBytes();
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Không đọc được tệp ảnh");
        }

        String format = validateImage(content);
        String bucket = config.getBucket();
        if (!StringUtils.hasText(bucket) || !StringUtils.hasText(config.getRegion())) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Chưa cấu hình lưu trữ ảnh AWS S3");
        }

        String key = "profile/" + UUID.randomUUID() + "." + format;
        try {
            S3Client client = clientProvider.getObject();
            String profileUrl = objectUrl(client, key);
            if (profileUrl.length() > 255) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "URL ảnh vượt quá 255 ký tự");
            }

            PutObjectRequest request = PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .contentType("image/" + format)
                    .build();

            client.putObject(request, RequestBody.fromBytes(content));
            return profileUrl;
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            log.warn("Không thể lưu ảnh đại diện trên S3, loại lỗi={}", exception.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Dịch vụ lưu trữ ảnh chưa khả dụng");
        }
    }

    @Override
    public void deleteProfileImage(String profileUrl) {
        // Chỉ xóa đúng khóa do ứng dụng tạo trong bucket đang cấu hình.
        int prefix = profileUrl.lastIndexOf("/profile/");
        if (prefix < 0) {
            return;
        }
        String key = profileUrl.substring(prefix + 1);
        if (!PROFILE_KEY.matcher(key).matches()) {
            return;
        }

        try {
            S3Client client = clientProvider.getObject();
            if (profileUrl.equals(objectUrl(client, key))) {
                DeleteObjectRequest request = DeleteObjectRequest.builder()
                        .bucket(config.getBucket())
                        .key(key)
                        .build();

                client.deleteObject(request);
            }
        } catch (RuntimeException exception) {
            log.warn("Không thể dọn ảnh S3, key={}, loại lỗi={}", key, exception.getClass().getSimpleName());
        }
    }

    private String objectUrl(S3Client client, String key) {
        return client.utilities()
                .getUrl(request -> request.bucket(config.getBucket()).key(key))
                .toExternalForm();
    }

    private String validateImage(byte[] content) {
        // Giải mã ảnh thật, không dựa vào tên tệp hoặc Content-Type do client khai báo.
        try (MemoryCacheImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(content))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IOException("Không nhận diện được ảnh");
            }

            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("jpeg") && !format.equals("png") && !format.equals("webp")) {
                    throw new IOException("Định dạng không hỗ trợ");
                }

                reader.setInput(input, true, true);
                // Giới hạn bộ nhớ giải nén trước khi cấp phát vùng đệm ảnh.
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels > MAX_PIXELS) {
                    throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Ảnh vượt quá 16 triệu điểm ảnh");
                }

                reader.read(0).flush();
                return format;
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
