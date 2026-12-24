# JDK 8 / 17 / 21 兼容性报告

> 本文关注**面单核心代码本身**（语言形式、标准库 API、反射与模块封装行为）能否直接放在 JDK 8、17、21 上编译运行，而不是 Maven 依赖版本号。

当前默认开发 JDK 为 **JDK 21**：

- 工程根目录 `.java-version` 为 `21`；
- 开发环境 `JAVA_HOME` 指向 JDK 21，IntelliJ 项目 SDK 为 21；
- 构建目标保持 Java 8 字节码（JDK 9+ 上 Maven 自动激活 `jdk9-plus-release-8` profile，追加 `--release 8`）。

## 1. 语言形式与标准库 API 扫描

对 `backend/src/main/java` 下 **35 个 Java 文件 / 2686 行**去注释、去字符串后逐行扫描：

| 检查类别 | 扫描结果 |
| --- | --- |
| Java 9+ 语法：`var`、`record`、`sealed`、switch 箭头表达式、`instanceof` 模式匹配、文本块、`yield` | 0 处 |
| Java 9+ 集合/流 API：`List.of`、`Set.of`、`Map.of`、`Map.entry`、`Optional.isEmpty`、`Stream.ofNullable`、`Collectors.toUnmodifiable*`、`Stream.toList()` | 0 处 |
| Java 11+ 字符串/文件 API：`String.isBlank/strip/repeat/formatted/transform/stripIndent`、`Files.readString/writeString`、`Path.of` | 0 处 |
| Java 9+ 工具/IO API：`InputStream.readAllBytes()`、`Objects.requireNonNullElse*`、`URLEncoder.encode(String, Charset)` | 0 处 |
| Java 21 API：`Thread.ofVirtual`、`StructuredTaskScope`、`Math.clamp`、SequencedCollection（`getFirst/getLast/reversed`）、`HexFormat`、`RandomGenerator` | 0 处 |
| 模块/内部 API：`ModuleLayer`、`getModule`、`privateLookupIn`、`canAccess`、`sun.misc.Unsafe`、`jdk.internal.*`、`com.sun.*` | 0 处 |
| 已移除/危险 API：`Class.newInstance`、`Runtime.runFinalizersOnExit`、`Thread.stop` | 0 处 |
| 扫描中出现的 2 个“疑似”项 | `Files.readAllBytes(Path)` 是 **Java 7** API（`FileService` 读取上传文件）；`cs.transform(new Matrix(at))` 是 **PDFBox 2.x** 的方法，不是 `String.transform`，均无兼容问题 |

其他基线确认：

- lambda、try-with-resources、菱形泛型、switch enum、`java.time` 都是 JDK 8 已有特性；
- 编码使用 `URLEncoder.encode(fileName, "UTF-8")`（String 重载），没有使用 Java 10+ 才有的 `encode(String, Charset)`；
- JDK 11+ 移除的 Java EE 模块（JAXB、Activation、Nashorn）没有直接使用；`javax.servlet` / `javax.validation` / `javax.annotation` 来自 Spring Boot 2.7 的依赖 jar，不依赖 JDK 内置模块，放在 JDK 17/21 上不会缺类。

## 2. 反射 / 注解处理专项检查（JDK 9+ 模块封装变化）

核心代码里所有反射点只处理**我们自己的类**，不反射 `java.*` / `jdk.*` 内部成员：

| 位置 | 用到的反射 API | 跨 JDK 结论 |
| --- | --- | --- |
| `LabelTemplateService.getDataSources()` / `findAnnotatedMethod()` | `ApplicationContext.getType`、`getDeclaredMethods`、`getAnnotation`、`getGenericReturnType`、`ParameterizedType` | 只扫描自有 Bean；泛型返回值按接口 `ParameterizedType` 判断，不依赖 `sun.reflect.generics.*` 内部实现类，JDK 9+ 内部重构无影响 |
| `LabelTemplateService.getDataSourceFields()` | `getDeclaredFields`、`getAnnotation` | 自有 DTO；注解都是 `@Retention(RUNTIME)`，JDK 8/17/21 的 `getAnnotation` 行为一致 |
| `LabelPrintService.findDataSourceMethod()` | `getDeclaredMethods`、`getAnnotation`、`Modifier`、`getParameterTypes` | 只匹配 public 方法；Spring CGLIB 代理通过剥离 `$$` 取父类；不调用 `setAccessible` |
| `LabelPrintService.convertToMaps()` | `getDeclaredFields`、`field.setAccessible(true)`、`Field.get` | 仅对自有 DTO 字段开启访问，不属于 JDK 内部模块；JDK 9+ 模块封装限制不影响，无需 `--add-opens` |
| `LabelPrintService.print()` | `Method.invoke` | 仅调用 public 数据源方法，无 `setAccessible`，JDK 8/17/21 行为一致 |

专项结论：

- 没有 `Class.forName`、`Unsafe`、`MethodHandles`、`privateLookupIn`、`getModule`，也没有对 JDK 内部类做 `setAccessible`；
- 启动参数不需要 `--add-opens` / `--add-exports`；
- JDK 21 运行日志中没有 `IllegalAccessException`、`InaccessibleObjectException` 或非法反射访问警告。

## 3. 实际验证结果

| 环境 | 验证内容 | 结果 |
| --- | --- | --- |
| **JDK 8**（Zulu JRE 8.0.514 真实运行） | 启动打包后的 jar → 数据源/字段/字体/模板查询/PDF 生成/图片上传与预览/带图片+旋转+横版模板打印/业务错误/删除，全链路 HTTP 冒烟 | ✅ 全部通过 |
| **JDK 17**（17.0.21.1） | `mvn clean package`：5 项集成测试（PDF 文本提取、条码、图片、旋转、横版、禁用/删除等） | ✅ 5/5 通过 |
| **JDK 21**（21.0.13.1，当前默认 JDK） | `mvn clean package`：5 项集成测试；最终 jar 在 JDK 21 上启动并完成数据源/字段/3 页 PDF 冒烟，日志无反射告警 | ✅ 通过 |
| 字节码 | `javap -verbose` 查看主类 | ✅ `major version: 52`（Java 8） |
| 编译约束 | JDK 9+ 构建时激活 `jdk9-plus-release-8`，用 `--release 8` 强制按 Java 8 语言/API 校验 | ✅ 已确认生效 |

> 💡 在只有 JDK 8 的机器上直接执行 `mvn package` 也可以编译（`jdk9-plus-release-8` profile 不激活，走 `source/target 1.8`）。

## 4. 本地验证命令

```bash
cd backend
mvn test
```
