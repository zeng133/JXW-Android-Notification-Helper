# JXW Boot Logger 1.0.0

面向 MTK Android 设备的启动故障采集模块，目标环境为 Magisk 28.1 / Android 8.1（API 27）。不修改 Framework、services.odex 或 services.vdex。

## 工作方式

1. `post-fs-data.sh` 尽早后台启动，`service.sh` 兜底；按 boot_id 加锁，避免同一次启动重复运行。
2. 早期日志先写入 `/data/adb/jxw-boot-logger/runs/`。
3. 记录全部 logcat buffer、早期 dmesg、延迟 dmesg 快照、系统启动属性，以及 pstore / tombstone / Dropbox 目录信息。
4. 最多等待 20 分钟检测 `sys.boot_completed=1`；启动完成后继续记录 3 分钟。
5. 停止记录后复制到 `/sdcard/BootLogs/`，逐文件使用 `cmp` 校验。校验成功后才删除 /data 原件。
6. 启动未完成或共享存储不可用时，日志保留在 /data；下次成功启动后归档待处理目录。

## 安装

- 首选：Magisk App → 模块 → 从本地安装 ZIP。
- Recovery：包含 `META-INF/com/google/android/update-binary` 和 `updater-script`。要求 Recovery 能解密并挂载 `/data`，且提供 BusyBox unzip 或 unzip。否则请使用 Magisk App 安装。

## 日志位置

- 内部暂存：`/data/adb/jxw-boot-logger/runs/`
- 自动归档：`/sdcard/BootLogs/`

每次启动使用独立 boot_id 目录，不覆盖其他启动记录。

## 构建

GitHub Actions 的 `Build JXW Boot Logger` 可手动运行，也会在模块目录变更时自动运行。构建产物为 `JXW-Boot-Logger-1.0.0.zip`。

## 限制

- 若内核在 /data 解锁/挂载前就崩溃，Android 层模块无法记录该阶段；pstore 是否可用取决于内核配置。
- 若启动一直未完成，日志留在 /data，不会自动复制，也不会删除。
- 模块只用于诊断，不会修改通知服务或系统分区。
