package com.chtrembl.petstore.function.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductItem {
    private Long id;
    private String name;
    private Integer quantity;
    private String photoURL;
}
