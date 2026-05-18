package com.smartmonitor.component;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.util.Duration;

/**
 * 侧边栏导航按钮组件
 * 支持图标 + 文字 + 选中状态 + 角标
 */
public class NavButton extends HBox {

    /** CSS伪类：选中状态 */
    private static final PseudoClass ACTIVE_PSEUDO_CLASS = PseudoClass.getPseudoClass("active");

    private final Label iconLabel;
    private final Label textLabel;
    private final Label badgeLabel;

    /** 页面标识（用于路由） */
    private final StringProperty pageId = new SimpleStringProperty("");

    /** 是否选中 */
    private final BooleanProperty active = new SimpleBooleanProperty(false);

    public NavButton(String icon, String text, String pageId) {
        this.pageId.set(pageId);

        // 图标
        iconLabel = new Label(icon);
        iconLabel.getStyleClass().add("nav-icon");
        iconLabel.setMinWidth(28);
        iconLabel.setAlignment(Pos.CENTER);

        // 文字
        textLabel = new Label(text);
        textLabel.getStyleClass().add("nav-text");

        // 角标（默认隐藏）
        badgeLabel = new Label();
        badgeLabel.getStyleClass().add("nav-badge");
        badgeLabel.setVisible(false);
        badgeLabel.setManaged(false);

        // 布局
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(10);
        getChildren().addAll(iconLabel, textLabel, badgeLabel);
        getStyleClass().add("nav-button");

        // 选中状态监听
        active.addListener((obs, oldVal, newVal) -> {
            pseudoClassStateChanged(ACTIVE_PSEUDO_CLASS, newVal);
        });

        // 工具提示
        Tooltip tooltip = new Tooltip(text);
        tooltip.setShowDelay(Duration.millis(500));
        Tooltip.install(this, tooltip);
    }

    // ---- 属性访问 ----

    public String getPageId() {
        return pageId.get();
    }

    public StringProperty pageIdProperty() {
        return pageId;
    }

    public boolean isActive() {
        return active.get();
    }

    public void setActive(boolean active) {
        this.active.set(active);
    }

    public BooleanProperty activeProperty() {
        return active;
    }

    /**
     * 设置角标数字
     */
    public void setBadge(int count) {
        if (count > 0) {
            badgeLabel.setText(count > 99 ? "99+" : String.valueOf(count));
            badgeLabel.setVisible(true);
            badgeLabel.setManaged(true);
        } else {
            badgeLabel.setVisible(false);
            badgeLabel.setManaged(false);
        }
    }

    /**
     * 设置图标
     */
    public void setIcon(String icon) {
        iconLabel.setText(icon);
    }

    /**
     * 设置文字
     */
    public void setNavText(String text) {
        textLabel.setText(text);
    }
}