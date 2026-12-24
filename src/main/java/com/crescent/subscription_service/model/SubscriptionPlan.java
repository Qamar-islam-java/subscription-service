
package com.crescent.subscription_service.model;

import jakarta.persistence.*;

@Entity
public class SubscriptionPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private Integer maxDoctors;
    private Integer maxPatients;
    private Double price;

    public Long getId(){ return id; }
    public String getName(){ return name; }
    public void setName(String name){ this.name=name; }
    public Integer getMaxDoctors(){ return maxDoctors; }
    public void setMaxDoctors(Integer maxDoctors){ this.maxDoctors=maxDoctors; }
    public Integer getMaxPatients(){ return maxPatients; }
    public void setMaxPatients(Integer maxPatients){ this.maxPatients=maxPatients; }
    public Double getPrice(){ return price; }
    public void setPrice(Double price){ this.price=price; }
}
