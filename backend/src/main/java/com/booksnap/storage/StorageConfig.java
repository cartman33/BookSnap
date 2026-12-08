package com.booksnap.storage;

import com.booksnap.auth.config.JwtProperties;
import com.booksnap.storage.local.LocalImageStorage;
import com.booksnap.storage.local.UrlSigner;
import com.booksnap.storage.s3.S3ImageStorage;
import java.nio.file.Path;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * booksnap.storage.type 값에 따라 이미지 저장소 구현을 골라 등록합니다.
 */
@Configuration
@EnableConfigurationProperties(StorageProperties.class)
public class StorageConfig {

  private static final Logger log = LoggerFactory.getLogger(StorageConfig.class);

  /**
   * 로컬 디스크 저장소 (기본값)
   */
  @Configuration
  @ConditionalOnProperty(prefix = "booksnap.storage", name = "type", havingValue = "local", matchIfMissing = true)
  static class LocalStorageConfig {

    @Bean
    LocalImageStorage imageStorage(StorageProperties props, JwtProperties jwtProperties) {
      StorageProperties.Local local = props.local();
      Path root = Path.of(local.dir());
      log.info("이미지 저장소: 로컬 디스크 ({})", root.toAbsolutePath().normalize());
      return new LocalImageStorage(
          root,
          new UrlSigner(jwtProperties.secret()),
          Duration.ofSeconds(local.urlTtlSeconds()),
          local.publicBaseUrl());
    }
  }

  /**
   * AWS S3 저장소
   */
  @Configuration
  @ConditionalOnProperty(prefix = "booksnap.storage", name = "type", havingValue = "s3")
  static class S3StorageConfig {

    @Bean
    S3Client s3Client(StorageProperties props) {
      return S3Client.builder().region(Region.of(props.s3().region())).build();
    }

    @Bean
    S3Presigner s3Presigner(StorageProperties props) {
      return S3Presigner.builder().region(Region.of(props.s3().region())).build();
    }

    @Bean
    S3ImageStorage imageStorage(S3Client s3Client, S3Presigner s3Presigner, StorageProperties props) {
      StorageProperties.S3 s3 = props.s3();
      if (s3.bucket() == null || s3.bucket().isBlank()) {
        throw new IllegalStateException("STORAGE_TYPE=s3 로 실행하려면 AWS_S3_BUCKET(버킷 이름)을 설정해야 합니다.");
      }
      log.info("이미지 저장소: AWS S3 (bucket={}, region={})", s3.bucket(), s3.region());
      return new S3ImageStorage(s3Client, s3Presigner, s3.bucket(), Duration.ofSeconds(s3.presignTtlSeconds()));
    }
  }
}
