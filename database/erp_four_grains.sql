-- Four default varieties. WarehouseSeed creates balanced opening batches and IN documents.
-- Run only in an initialized application database, not before erp_complete_schema.sql.
INSERT IGNORE INTO wh_grain(code,name,unit,remark,created_at,updated_at) VALUES
('PADDY','稻谷','吨','课程演示品种',NOW(),NOW()),
('WHEAT','小麦','吨','课程演示品种',NOW(),NOW()),
('CORN','玉米','吨','课程演示品种',NOW(),NOW()),
('RICE','大米','吨','课程演示品种',NOW(),NOW());
