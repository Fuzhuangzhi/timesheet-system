package com.timesheet.service;

import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;
import com.timesheet.common.ApiException;
import com.timesheet.common.Jsons;
import com.timesheet.domain.StorageConfig;
import com.timesheet.domain.StorageType;
import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPClient;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;

@Service
public class StorageService {
    public Map<String, Object> test(StorageType type, StorageConfig config) {
        String adapter = adapter(type);
        try {
            return switch (adapter) {
                case "local", "shared" -> testDirectory(config);
                case "ftp" -> testFtp(config);
                case "sftp" -> testSftp(config);
                case "s3" -> testS3(config);
                default -> Map.of("ok", false, "message", "不支持的存储适配：" + adapter);
            };
        } catch (ApiException ex) {
            return Map.of("ok", false, "message", ex.getMessage());
        } catch (Exception ex) {
            return Map.of("ok", false, "message", "连接失败：" + ex.getMessage());
        }
    }

    public String store(StorageType type, StorageConfig config, String storedName, byte[] bytes) {
        String adapter = adapter(type);
        try {
            return switch (adapter) {
                case "local", "shared" -> storeDirectory(config, storedName, bytes);
                case "ftp" -> storeFtp(config, storedName, bytes);
                case "sftp" -> storeSftp(config, storedName, bytes);
                case "s3" -> storeS3(config, storedName, bytes);
                default -> throw new ApiException("STORAGE_NOT_READY", "不支持的存储适配：" + adapter, 422);
            };
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException("INTERNAL_ERROR", "附件保存失败：" + ex.getMessage(), 500);
        }
    }

    public byte[] read(StorageConfig config, StorageType type, String storagePath) {
        try {
            if (storagePath != null && Files.exists(Path.of(storagePath))) {
                return Files.readAllBytes(Path.of(storagePath));
            }
            String adapter = adapter(type);
            String key = remoteKey(storagePath);
            return switch (adapter) {
                case "local", "shared" -> Files.readAllBytes(Path.of(config.getBasePath()).resolve(key));
                case "ftp" -> readFtp(config, key);
                case "sftp" -> readSftp(config, key);
                case "s3" -> readS3(config, key);
                default -> throw new ApiException("STORAGE_NOT_READY", "不支持的存储适配：" + adapter, 422);
            };
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException("INTERNAL_ERROR", "附件读取失败", 500);
        }
    }

    private Map<String, Object> testDirectory(StorageConfig config) throws Exception {
        String path = config.getBasePath();
        if (path == null || path.isBlank()) return Map.of("ok", false, "message", "目录路径未配置");
        Path dir = Path.of(path);
        Files.createDirectories(dir);
        Path probe = dir.resolve(".timesheet-write-test");
        Files.writeString(probe, "ok");
        Files.deleteIfExists(probe);
        return Map.of("ok", true, "message", "目录可读写");
    }

    private String storeDirectory(StorageConfig config, String storedName, byte[] bytes) throws Exception {
        Path dir = Path.of(config.getBasePath());
        Files.createDirectories(dir);
        Path path = dir.resolve(storedName);
        Files.write(path, bytes);
        return path.toAbsolutePath().toString();
    }

    private Map<String, Object> testFtp(StorageConfig config) throws Exception {
        FTPClient ftp = connectFtp(config);
        ftp.logout();
        ftp.disconnect();
        return Map.of("ok", true, "message", "FTP 连接成功");
    }

    private String storeFtp(StorageConfig config, String storedName, byte[] bytes) throws Exception {
        FTPClient ftp = connectFtp(config);
        try (ByteArrayInputStream in = new ByteArrayInputStream(bytes)) {
            if (!ftp.storeFile(storedName, in)) throw new ApiException("INTERNAL_ERROR", "FTP 上传失败", 500);
        } finally {
            ftp.logout();
            ftp.disconnect();
        }
        return "ftp:" + config.getId() + ":" + storedName;
    }

    private byte[] readFtp(StorageConfig config, String key) throws Exception {
        FTPClient ftp = connectFtp(config);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            if (!ftp.retrieveFile(key, out)) throw new ApiException("NOT_FOUND", "附件不存在", 404);
            return out.toByteArray();
        } finally {
            ftp.logout();
            ftp.disconnect();
        }
    }

    private FTPClient connectFtp(StorageConfig config) throws Exception {
        Map<String, Object> cfg = cfg(config);
        String host = first(cfg, "host", "endpoint");
        String user = first(cfg, "username", "access_key");
        String password = first(cfg, "password", "secret_key");
        if (host.isBlank() || user.isBlank() || password.isBlank()) {
            throw new ApiException("STORAGE_NOT_READY", "FTP 未配置主机或账号密钥", 422);
        }
        FTPClient ftp = new FTPClient();
        ftp.connect(host, Integer.parseInt(str(cfg.getOrDefault("port", "21"))));
        if (!ftp.login(user, password)) throw new ApiException("STORAGE_NOT_READY", "FTP 登录失败", 422);
        ftp.enterLocalPassiveMode();
        ftp.setFileType(FTP.BINARY_FILE_TYPE);
        String base = config.getBasePath();
        if (base != null && !base.isBlank()) ftp.changeWorkingDirectory(base);
        return ftp;
    }

    private Map<String, Object> testSftp(StorageConfig config) throws Exception {
        Session session = connectSftp(config);
        session.disconnect();
        return Map.of("ok", true, "message", "SFTP 连接成功");
    }

    private String storeSftp(StorageConfig config, String storedName, byte[] bytes) throws Exception {
        Session session = connectSftp(config);
        ChannelSftp sftp = (ChannelSftp) session.openChannel("sftp");
        sftp.connect();
        try (ByteArrayInputStream in = new ByteArrayInputStream(bytes)) {
            String base = config.getBasePath();
            if (base != null && !base.isBlank()) sftp.cd(base);
            sftp.put(in, storedName);
        } finally {
            sftp.disconnect();
            session.disconnect();
        }
        return "sftp:" + config.getId() + ":" + storedName;
    }

    private byte[] readSftp(StorageConfig config, String key) throws Exception {
        Session session = connectSftp(config);
        ChannelSftp sftp = (ChannelSftp) session.openChannel("sftp");
        sftp.connect();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            String base = config.getBasePath();
            if (base != null && !base.isBlank()) sftp.cd(base);
            sftp.get(key, out);
            return out.toByteArray();
        } finally {
            sftp.disconnect();
            session.disconnect();
        }
    }

    private Session connectSftp(StorageConfig config) throws Exception {
        Map<String, Object> cfg = cfg(config);
        String host = first(cfg, "host", "endpoint");
        String user = first(cfg, "username", "access_key");
        String password = first(cfg, "password", "secret_key");
        if (host.isBlank() || user.isBlank() || password.isBlank()) {
            throw new ApiException("STORAGE_NOT_READY", "SFTP 未配置主机或账号密钥", 422);
        }
        JSch jsch = new JSch();
        Session session = jsch.getSession(user, host, Integer.parseInt(str(cfg.getOrDefault("port", "22"))));
        session.setPassword(password);
        Properties props = new Properties();
        props.put("StrictHostKeyChecking", "no");
        session.setConfig(props);
        session.connect(8000);
        return session;
    }

    private Map<String, Object> testS3(StorageConfig config) {
        try (S3Client client = s3(config)) {
            client.listBuckets();
            return Map.of("ok", true, "message", "对象存储连接成功");
        }
    }

    private String storeS3(StorageConfig config, String storedName, byte[] bytes) {
        Map<String, Object> cfg = cfg(config);
        String bucket = bucket(config, cfg);
        String key = prefix(config) + storedName;
        try (S3Client client = s3(config)) {
            client.putObject(PutObjectRequest.builder().bucket(bucket).key(key).build(), RequestBody.fromBytes(bytes));
        }
        return "s3:" + config.getId() + ":" + key;
    }

    private byte[] readS3(StorageConfig config, String key) {
        Map<String, Object> cfg = cfg(config);
        try (S3Client client = s3(config)) {
            return client.getObjectAsBytes(GetObjectRequest.builder().bucket(bucket(config, cfg)).key(key).build()).asByteArray();
        }
    }

    private S3Client s3(StorageConfig config) {
        Map<String, Object> cfg = cfg(config);
        String access = str(cfg.get("access_key"));
        String secret = str(cfg.get("secret_key"));
        String endpoint = first(cfg, "endpoint", "host");
        if (access.isBlank() || secret.isBlank() || bucket(config, cfg).isBlank()) {
            throw new ApiException("STORAGE_NOT_READY", "对象存储未配置访问密钥或存储桶", 422);
        }
        var builder = S3Client.builder()
                .region(Region.of(str(cfg.getOrDefault("region", "us-east-1"))))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(access, secret)))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build());
        if (!endpoint.isBlank()) builder.endpointOverride(URI.create(endpoint));
        return builder.build();
    }

    private String bucket(StorageConfig config, Map<String, Object> cfg) {
        String bucket = str(cfg.get("bucket"));
        if (!bucket.isBlank()) return bucket;
        String path = config.getBasePath() == null ? "" : config.getBasePath();
        int slash = path.indexOf('/');
        return slash < 0 ? path : path.substring(0, slash);
    }

    private String prefix(StorageConfig config) {
        String path = config.getBasePath() == null ? "" : config.getBasePath();
        int slash = path.indexOf('/');
        if (slash < 0 || slash == path.length() - 1) return "";
        String prefix = path.substring(slash + 1);
        return prefix.endsWith("/") ? prefix : prefix + "/";
    }

    private String remoteKey(String storagePath) {
        if (storagePath == null) return "";
        int idx = storagePath.indexOf(':', storagePath.indexOf(':') + 1);
        return idx < 0 ? storagePath : storagePath.substring(idx + 1);
    }

    private Map<String, Object> cfg(StorageConfig config) {
        return Jsons.map(config.getConfigEncrypted());
    }

    private String adapter(StorageType type) {
        return type == null || type.getAdapter() == null ? "" : type.getAdapter();
    }

    private String str(Object value) {
        return value == null ? "" : value.toString().trim();
    }

    private String first(Map<String, Object> cfg, String primary, String fallback) {
        String value = str(cfg.get(primary));
        return value.isBlank() ? str(cfg.get(fallback)) : value;
    }
}
