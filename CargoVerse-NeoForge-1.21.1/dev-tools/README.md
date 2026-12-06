# CargoVerse 开发工具

本目录统一存放项目自制的小型开发与资源制作工具。每个工具使用独立子目录，附入口文件和使用说明；HTML 工具优先支持直接打开、离线使用。后续粒子效果编辑器、水面动态纹理编辑器等也放在这里。

本目录与模组工程一起维护，不参与模组运行时资源打包。工程脚本仍见 [`tools/`](../tools/README.md)，测试入口见 [`testing/`](../testing/README.md)。

- [Minecraft 程序化动态贴图生成器](procedural-texture-generator/index.html)：离线 HTML 工具，生成无缝像素动画并导出 Minecraft 贴图、Sprite Sheet 或 PNG 序列。见[使用说明](procedural-texture-generator/README.md)。
- [粒子源码可视化编辑器](particle-source-editor/index.html)：滑条、可视化行为步骤与代码双向编辑，离线三维预览，导出 NeoForge 1.21.1 Java 源码和贴图，不需要额外运行时读取器。见[使用说明](particle-source-editor/README.md)。
