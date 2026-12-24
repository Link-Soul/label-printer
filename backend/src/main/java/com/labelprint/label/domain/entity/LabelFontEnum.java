package com.labelprint.label.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

/**
 * 面单可用字体（普通版 + 加粗版），字体文件位于 classpath:/fonts/。
 * 加粗版文件名为空时渲染回退普通版。
 *
 * <p>开源最小演示版仅内置三款 OFL 字体，如需扩充请放入字体文件并在此登记。</p>
 */
@Getter
@AllArgsConstructor
public enum LabelFontEnum {

    SOURCE_HAN_SANS_SC("思源黑体（简体）", "SourceHanSansSC-Regular.ttf", "SourceHanSansSC-Bold.ttf"),
    NOTO_SANS_KR("Noto Sans KR", "NotoSansKR.ttf", "NotoSansKR-Bold.ttf"),
    NANUM_GOTHIC("Nanum Gothic", "NanumGothic.ttf", "NanumGothic-Bold.ttf");

    /** 字体名称（稳定标识，模板/前端下拉使用） */
    private final String name;

    /** 普通版资源文件名 */
    private final String normalFile;

    /** 加粗版资源文件名（可空 = 无加粗版，渲染回退普通版） */
    private final String boldFile;

    /** 前台/后台下拉列表：所有字体名称 */
    public static List<String> listNames() {
        List<String> names = new ArrayList<>();
        for (LabelFontEnum font : values()) {
            names.add(font.getName());
        }
        return names;
    }

    /** 根据名称获取枚举 */
    public static LabelFontEnum getByName(String name) {
        for (LabelFontEnum font : values()) {
            if (font.getName().equals(name)) {
                return font;
            }
        }
        return null;
    }

    /** 按任意可读标识匹配枚举：兼容 name / normalFile / 去扩展名，用于兼容旧模板配置 */
    public static LabelFontEnum getByValue(String any) {
        if (any == null || any.isEmpty()) {
            return null;
        }
        String stripped = any.replaceFirst("(?i)\\.(ttf|ttc)$", "");
        for (LabelFontEnum font : values()) {
            if (font.name.equals(any)
                    || font.normalFile.equals(any)
                    || font.name.equals(stripped)
                    || font.normalFile.replaceFirst("(?i)\\.(ttf|ttc)$", "").equals(stripped)) {
                return font;
            }
        }
        return null;
    }
}
