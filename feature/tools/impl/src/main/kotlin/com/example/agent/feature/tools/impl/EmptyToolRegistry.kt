package com.example.agent.feature.tools.impl

import com.example.agent.feature.tools.api.ToolDescriptor
import com.example.agent.feature.tools.api.ToolRegistry

public class EmptyToolRegistry : ToolRegistry {
    internal val featureNameResId: Int = R.string.tools_feature_name

    override fun availableTools(): List<ToolDescriptor> = emptyList()
}
