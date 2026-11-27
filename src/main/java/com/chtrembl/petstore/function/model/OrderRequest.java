package com.chtrembl.petstore.function.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class OrderRequest {
    private String id;
    private String email;
    private List<ProductItem> products;
    private String status;
    private Boolean complete;
}
