package com.booksnap.storage.s3;

import com.booksnap.image.ImageType;
import com.booksnap.storage.ImageKeys;
import com.booksnap.storage.ImageStorage;
import com.booksnap.storage.StorageException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

/**
 * 이미지를 AWS S3 버킷에 저장하는 저장소입니다.
 *
 * <p>버킷은 비공개(퍼블릭 액세스 차단)로 두고, 조회할 때마다 일정 시간만 유효한 presigned GET URL을 만들어 줍니다.
 * 자격 증명은 AWS SDK의 기본 순서(환경 변수 AWS_ACCESS_KEY_ID/AWS_SECRET_ACCESS_KEY, EC2 인스턴스 역할 등)로 찾습니다.
 */
public class S3ImageStorage implements ImageStorage {

  private final S3Client s3;
  private final S3Presigner presigner;
  private final String bucket;
  private final Duration presignTtl;

  public S3ImageStorage(S3Client s3, S3Presigner presigner, String bucket, Duration presignTtl) {
    this.s3 = s3;
    this.presigner = presigner;
    this.bucket = bucket;
    this.presignTtl = presignTtl;
  }

  @Override
  public String store(Long userId, byte[] content, ImageType type) {
    String key = ImageKeys.generate(userId, type, LocalDate.now(ZoneOffset.UTC));
    PutObjectRequest request =
        PutObjectRequest.builder()
            .bucket(bucket)
            .key(key)
            .contentType(type.mimeType())
            .build();
    try {
      s3.putObject(request, RequestBody.fromBytes(content));
      return key;
    } catch (SdkException e) {
      throw new StorageException("S3 업로드에 실패했습니다: s3://" + bucket + "/" + key, e);
    }
  }

  @Override
  public String accessUrl(String key) {
    GetObjectPresignRequest request =
        GetObjectPresignRequest.builder()
            .signatureDuration(presignTtl)
            .getObjectRequest(get -> get.bucket(bucket).key(key))
            .build();
    // presigned URL은 서명 계산만으로 만들어집니다. (S3에 요청을 보내지 않습니다.)
    return presigner.presignGetObject(request).url().toString();
  }

  @Override
  public void delete(String key) {
    try {
      s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
    } catch (SdkException e) {
      throw new StorageException("S3 객체 삭제에 실패했습니다: s3://" + bucket + "/" + key, e);
    }
  }
}
