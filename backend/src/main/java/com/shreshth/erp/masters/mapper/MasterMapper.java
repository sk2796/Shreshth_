package com.shreshth.erp.masters.mapper;

import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.entity.Customer;
import com.shreshth.erp.masters.entity.Farmer;
import com.shreshth.erp.masters.entity.PriceList;
import com.shreshth.erp.masters.entity.PriceListItem;
import com.shreshth.erp.masters.entity.Product;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.StorageLocation;
import com.shreshth.erp.masters.entity.TaxRate;
import com.shreshth.erp.masters.entity.Unit;
import com.shreshth.erp.masters.entity.Warehouse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper
public interface MasterMapper {

    MasterDtos.UnitDto toDto(Unit entity);
    void updateEntity(MasterDtos.UnitRequest request, @MappingTarget Unit entity);

    MasterDtos.TaxRateDto toDto(TaxRate entity);
    void updateEntity(MasterDtos.TaxRateRequest request, @MappingTarget TaxRate entity);

    MasterDtos.WarehouseDto toDto(Warehouse entity);
    void updateEntity(MasterDtos.WarehouseRequest request, @MappingTarget Warehouse entity);

    @Mapping(target = "warehouseId", source = "warehouse.id")
    @Mapping(target = "warehouseCode", source = "warehouse.code")
    @Mapping(target = "warehouseName", source = "warehouse.name")
    MasterDtos.StorageLocationDto toDto(StorageLocation entity);

    MasterDtos.FarmerDto toDto(Farmer entity);

    @Mapping(target = "paymentTermsDays", expression = "java(request.paymentTermsDays() != null ? request.paymentTermsDays() : 0)")
    void updateEntity(MasterDtos.FarmerRequest request, @MappingTarget Farmer entity);

    MasterDtos.CustomerDto toDto(Customer entity);
    void updateEntity(MasterDtos.CustomerRequest request, @MappingTarget Customer entity);

    @Mapping(target = "taxRateId", source = "taxRate.id")
    @Mapping(target = "taxRateCode", source = "taxRate.code")
    @Mapping(target = "baseUnitId", source = "baseUnit.id")
    @Mapping(target = "baseUnitCode", source = "baseUnit.code")
    MasterDtos.ProductDto toDto(Product entity);

    @Mapping(target = "productId", source = "product.id")
    @Mapping(target = "productCode", source = "product.code")
    @Mapping(target = "productName", source = "product.name")
    @Mapping(target = "itemType", source = "product.itemType")
    @Mapping(target = "unitId", source = "unit.id")
    @Mapping(target = "unitCode", source = "unit.code")
    MasterDtos.SkuDto toDto(Sku entity);

    @Mapping(target = "skuId", source = "sku.id")
    @Mapping(target = "skuCode", source = "sku.code")
    @Mapping(target = "skuName", source = "sku.name")
    MasterDtos.PriceListItemDto toDto(PriceListItem entity);

    @Mapping(target = "isDefault", source = "default")
    MasterDtos.PriceListDto toDto(PriceList entity);
}
