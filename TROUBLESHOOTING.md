# 构建问题排查

## 问题：buildPlugin 失败 - Connection reset

### 错误信息
```
Could not GET 'https://d2cico3c979uwg.cloudfront.net/...'
Connection reset
```

### 原因
网络连接问题，无法从 JetBrains 仓库下载依赖。

### 解决方案

#### 方案 1：配置代理（推荐）

如果您的网络需要代理，可以在 `gradle.properties` 中添加：

```properties
systemProp.http.proxyHost=your.proxy.host
systemProp.http.proxyPort=8080
systemProp.https.proxyHost=your.proxy.host
systemProp.https.proxyPort=8080
```

#### 方案 2：重试构建

网络问题可能是暂时的，可以多次重试：

```bash
./gradlew buildPlugin --refresh-dependencies
```

#### 方案 3：使用本地缓存

如果之前成功下载过依赖，可以尝试：

```bash
# 清理配置缓存
./gradlew clean --no-configuration-cache

# 重新构建
./gradlew buildPlugin --no-configuration-cache
```

#### 方案 4：检查网络连接

测试是否可以访问 JetBrains 仓库：

```bash
curl -I https://cache-redirector.jetbrains.com/www.jetbrains.com/intellij-repository/releases/
```

#### 方案 5：使用 VPN 或更换网络

如果在中国大陆，可能需要使用 VPN 或配置镜像源。

#### 方案 6：跳过可选任务

如果只是构建插件 ZIP，可以跳过一些可选任务：

```bash
./gradlew buildPlugin -x buildSearchableOptions --no-configuration-cache
```

### 临时解决方案

如果急需构建，可以：

1. **使用已下载的依赖**：
   - 检查 `~/.gradle/caches` 目录
   - 如果之前成功下载过，依赖可能已缓存

2. **手动下载依赖**（不推荐）：
   - 从错误信息中获取依赖 URL
   - 手动下载到本地仓库

3. **使用其他网络环境**：
   - 更换网络
   - 使用 VPN
   - 使用移动热点

### 验证网络连接

```bash
# 测试 JetBrains 仓库连接
ping cache-redirector.jetbrains.com

# 测试 CloudFront CDN
ping d2cico3c979uwg.cloudfront.net
```

### 常见问题

**Q: 为什么之前可以，现在不行？**
A: 可能是网络环境变化、防火墙设置或 JetBrains 服务器临时问题。

**Q: 可以离线构建吗？**
A: 如果依赖已缓存，可以尝试 `--offline`，但首次构建必须在线下载依赖。

**Q: 如何配置国内镜像？**
A: JetBrains 仓库没有官方国内镜像，建议使用 VPN 或代理。

