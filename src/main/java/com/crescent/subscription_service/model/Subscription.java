
package com.crescent.subscription_service.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
public class Subscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String tenantId;
    private Long planId;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status;

    public Long getId(){ return id; }
    public String getTenantId(){ return tenantId; }
    public void setTenantId(String tenantId){ this.tenantId=tenantId; }
    public Long getPlanId(){ return planId; }
    public void setPlanId(Long planId){ this.planId=planId; }
    public LocalDate getStartDate(){ return startDate; }
    public void setStartDate(LocalDate startDate){ this.startDate=startDate; }
    public LocalDate getEndDate(){ return endDate; }
    public void setEndDate(LocalDate endDate){ this.endDate=endDate; }
    public String getStatus(){ return status; }
    public void setStatus(String status){ this.status=status; }
}
