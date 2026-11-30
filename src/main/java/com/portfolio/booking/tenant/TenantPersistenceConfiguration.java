package com.portfolio.booking.tenant;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class TenantPersistenceConfiguration {

    @Bean
    TenantMembershipService tenantMembershipService(
            ObjectProvider<TenantRepository> tenants,
            ObjectProvider<TenantMembershipRepository> memberships) {
        TenantRepository tenantRepository = tenants.getIfAvailable();
        TenantMembershipRepository membershipRepository = memberships.getIfAvailable();
        return tenantRepository == null || membershipRepository == null
                ? null
                : new TenantMembershipService(tenantRepository, membershipRepository);
    }

    @Bean(initMethod = "migrate")
    Flyway tenantFlyway(ObjectProvider<DataSource> dataSources) {
        DataSource dataSource = dataSources.getIfAvailable();
        return dataSource == null ? null : Flyway.configure().dataSource(dataSource).load();
    }

    @Bean
    static BeanFactoryPostProcessor migrateBeforeJpa() {
        return beanFactory -> {
            if (beanFactory.containsBeanDefinition("entityManagerFactory")) {
                beanFactory.getBeanDefinition("entityManagerFactory").setDependsOn("tenantFlyway");
            }
        };
    }
}
