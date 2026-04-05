package com.navigation.converter.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;

import java.net.URI;

/**
 * Configures the AWS SDK v2 {@link S3Client} bean.
 *
 * <p>Credentials are resolved by the standard
 * {@link DefaultCredentialsProvider} chain:
 * <ol>
 *   <li>Environment variables ({@code AWS_ACCESS_KEY_ID} / {@code AWS_SECRET_ACCESS_KEY})</li>
 *   <li>Java system properties</li>
 *   <li>AWS credentials file</li>
 *   <li>ECS container credentials</li>
 *   <li>EC2/EKS instance metadata (IRSA / IAM role for service accounts)</li>
 * </ol>
 *
 * <p>When running on Kubernetes, the recommended approach is IRSA
 * (IAM Roles for Service Accounts): annotate the service account with the
 * IAM role ARN and set {@code AWS_ROLE_ARN} + {@code AWS_WEB_IDENTITY_TOKEN_FILE}.
 * The credential chain picks this up automatically – no secret mounts needed.
 */
@Configuration
public class S3ClientConfig {

    @Bean
    public S3Client s3Client(ConverterConfig config) {
        S3ClientBuilder builder = S3Client.builder()
                .region(Region.of(config.getAwsRegion()))
                .credentialsProvider(DefaultCredentialsProvider.create())
                .httpClient(UrlConnectionHttpClient.create());

        // Allow overriding the endpoint (e.g. LocalStack for local dev / CI)
        String endpointUrl = config.getS3EndpointUrl();
        if (endpointUrl != null && !endpointUrl.isBlank()) {
            builder.endpointOverride(URI.create(endpointUrl))
                   .forcePathStyle(true); // required by LocalStack
        }

        return builder.build();
    }
}
