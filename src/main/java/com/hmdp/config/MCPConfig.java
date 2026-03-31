package com.hmdp.config;

import dev.langchain4j.mcp.McpToolProvider;
import dev.langchain4j.mcp.client.DefaultMcpClient;
import dev.langchain4j.mcp.client.McpClient;
import dev.langchain4j.mcp.client.transport.McpTransport;
import dev.langchain4j.mcp.client.transport.stdio.StdioMcpTransport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Configuration
public class MCPConfig {

    @Value("${amap.mcp.api-key}")
    private String apiKey;

    @Bean
    public McpToolProvider mcpToolProvider() {
        String npxPath = "D:\\Program Files\\nodejs\\npx.ps1";

        McpTransport transport = new StdioMcpTransport.Builder()
                .command(List.of("cmd.exe", "/c", "npx", "-y", "@amap/amap-maps-mcp-server"))
                .environment(Map.of("AMAP_MAPS_API_KEY", apiKey))
                .logEvents(true) // 是否在日志中打印流量
                .build();
        McpClient mcpClient = new DefaultMcpClient.Builder()
                .transport(transport)
                .build();
        McpToolProvider toolProvider = McpToolProvider.builder()
                .mcpClients(mcpClient)
                .build();
        return toolProvider;
    }
}
