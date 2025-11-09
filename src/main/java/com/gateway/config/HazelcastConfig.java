package com.gateway.config;

import com.hazelcast.config.Config;
import com.hazelcast.config.NetworkConfig;
import com.hazelcast.core.Hazelcast;
import com.hazelcast.core.HazelcastInstance;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class HazelcastConfig {
    
    @Value("${hazelcast.cluster-name:api-gateway-cluster}")
    private String clusterName;
    
    @Value("${hazelcast.network.port:5701}")
    private int port;
    
    @Bean
    public HazelcastInstance hazelcastInstance() {
        Config config = new Config();
        config.setClusterName(clusterName);
        
        NetworkConfig networkConfig = config.getNetworkConfig();
        networkConfig.setPort(port);
        networkConfig.setPortAutoIncrement(true);
        
        networkConfig.getJoin().getMulticastConfig().setEnabled(true);
        networkConfig.getJoin().getTcpIpConfig().setEnabled(false);
        
        return Hazelcast.newHazelcastInstance(config);
    }
}
