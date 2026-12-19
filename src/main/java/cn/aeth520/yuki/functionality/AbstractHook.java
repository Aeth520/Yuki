package cn.aeth520.yuki.functionality;

import cn.aeth520.yuki.core.plugin.interfaces.Hook;

import lombok.Getter;

@Getter
public abstract class AbstractHook implements Hook {
    public boolean enabled = false;
}
