package com.labelprint.label.domain;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 纸张方向枚举。
 */
@Getter
@AllArgsConstructor
public enum OrientationEnum {

    PORTRAIT("PORTRAIT", "竖版"),
    LANDSCAPE("LANDSCAPE", "横版");

    private final String value;

    private final String desc;
}
