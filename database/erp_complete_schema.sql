-- MySQL 8 schema exported from the verified application; use in an EMPTY database only.

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
DROP TABLE IF EXISTS `dispatch_plan`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dispatch_plan` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `adjustment_note` varchar(800) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `code` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_by` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `distance_km` decimal(10,2) NOT NULL,
  `grain_type` varchar(40) COLLATE utf8mb4_unicode_ci NOT NULL,
  `recommend_reason` varchar(1000) COLLATE utf8mb4_unicode_ci NOT NULL,
  `route_path` varchar(800) COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` enum('ADJUSTED','COMPLETED','CONFIRMED','DRAFT','REJECTED') COLLATE utf8mb4_unicode_ci NOT NULL,
  `suggested_quantity` decimal(12,2) NOT NULL,
  `alert_id` bigint NOT NULL,
  `source_node_id` bigint NOT NULL,
  `target_node_id` bigint NOT NULL,
  `vehicle_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKkj68q67tanc2vtfpj8jiqagpm` (`code`),
  KEY `FKgo46qqbmd7gtsxkui3dcejy88` (`alert_id`),
  KEY `FKgl0yx73fry3tk20y4u4gu8yx5` (`source_node_id`),
  KEY `FK9vbdekj06sb8ubwjfc3t3ct6u` (`target_node_id`),
  KEY `FK44w94hvsjsp6qyvsabq54ahma` (`vehicle_id`),
  CONSTRAINT `FK44w94hvsjsp6qyvsabq54ahma` FOREIGN KEY (`vehicle_id`) REFERENCES `vehicle` (`id`),
  CONSTRAINT `FK9vbdekj06sb8ubwjfc3t3ct6u` FOREIGN KEY (`target_node_id`) REFERENCES `supply_node` (`id`),
  CONSTRAINT `FKgl0yx73fry3tk20y4u4gu8yx5` FOREIGN KEY (`source_node_id`) REFERENCES `supply_node` (`id`),
  CONSTRAINT `FKgo46qqbmd7gtsxkui3dcejy88` FOREIGN KEY (`alert_id`) REFERENCES `risk_alert` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `execution_feedback`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `execution_feedback` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `content` varchar(600) COLLATE utf8mb4_unicode_ci NOT NULL,
  `execution_status` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL,
  `feedback_by` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `feedback_time` datetime(6) NOT NULL,
  `feedback_type` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL,
  `plan_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKri6scs4290gfx63h829mxdqby` (`plan_id`),
  CONSTRAINT `FKri6scs4290gfx63h829mxdqby` FOREIGN KEY (`plan_id`) REFERENCES `dispatch_plan` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `inventory`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `inventory` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `available_stock` decimal(12,2) NOT NULL,
  `current_stock` decimal(12,2) NOT NULL,
  `daily_consumption` decimal(12,2) NOT NULL,
  `grain_type` varchar(40) COLLATE utf8mb4_unicode_ci NOT NULL,
  `safety_stock` decimal(12,2) NOT NULL,
  `unit` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `node_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_inventory_node_grain` (`node_id`,`grain_type`),
  CONSTRAINT `FKbkgjicqdk400wi71jhgy930mg` FOREIGN KEY (`node_id`) REFERENCES `supply_node` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=27 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `iot_grain_data`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `iot_grain_data` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `collected_at` datetime(6) NOT NULL,
  `humidity` decimal(5,2) NOT NULL,
  `temperature` decimal(5,2) NOT NULL,
  `node_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_iot_node_time` (`node_id`,`collected_at`),
  CONSTRAINT `FKisxy2fipa6bi14nt02fv1lnv4` FOREIGN KEY (`node_id`) REFERENCES `supply_node` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=61 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `logistics_route`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `logistics_route` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `code` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL,
  `distance_km` decimal(10,2) NOT NULL,
  `name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `remark` varchar(300) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `risk_level` enum('CRITICAL','HIGH','LOW','MEDIUM') COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` enum('CLOSED','CONGESTED','NORMAL') COLLATE utf8mb4_unicode_ci NOT NULL,
  `end_node_id` bigint NOT NULL,
  `start_node_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKgdxqptvltfud2bswwailiowr4` (`code`),
  KEY `FK42smmyctsw5ii525u3yfo6foi` (`end_node_id`),
  KEY `FK3uxrtd5fy29bjpjd7r6ebp58j` (`start_node_id`),
  CONSTRAINT `FK3uxrtd5fy29bjpjd7r6ebp58j` FOREIGN KEY (`start_node_id`) REFERENCES `supply_node` (`id`),
  CONSTRAINT `FK42smmyctsw5ii525u3yfo6foi` FOREIGN KEY (`end_node_id`) REFERENCES `supply_node` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `operation_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `operation_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `action` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `content` varchar(1000) COLLATE utf8mb4_unicode_ci NOT NULL,
  `ip_address` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `module` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `operation_time` datetime(6) NOT NULL,
  `user_id` bigint DEFAULT NULL,
  `username` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `risk_alert`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `risk_alert` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `alarm_time` datetime(6) NOT NULL,
  `code` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL,
  `detail` varchar(800) COLLATE utf8mb4_unicode_ci NOT NULL,
  `handled_at` datetime(6) DEFAULT NULL,
  `handled_by` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `level` enum('CRITICAL','HIGH','LOW','MEDIUM') COLLATE utf8mb4_unicode_ci NOT NULL,
  `risk_type` enum('HUMIDITY','INVENTORY','REGIONAL_SUPPLY','TEMPERATURE','TRAFFIC','WEATHER') COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` enum('ANALYZING','CLOSED','CONFIRMED','IGNORED','NEW') COLLATE utf8mb4_unicode_ci NOT NULL,
  `suggestion` varchar(400) COLLATE utf8mb4_unicode_ci NOT NULL,
  `node_id` bigint DEFAULT NULL,
  `route_id` bigint DEFAULT NULL,
  `rule_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKcggwvugaoyi5iikl8cvwd1bmo` (`code`),
  KEY `idx_alert_status_time` (`status`,`alarm_time`),
  KEY `FKicld89ajrd9p2swiit5k3wms7` (`node_id`),
  KEY `FK1087juq6q2b5fk507e7umiyxr` (`route_id`),
  KEY `FKq1ph3yojpbqs10aqpuggo40dg` (`rule_id`),
  CONSTRAINT `FK1087juq6q2b5fk507e7umiyxr` FOREIGN KEY (`route_id`) REFERENCES `logistics_route` (`id`),
  CONSTRAINT `FKicld89ajrd9p2swiit5k3wms7` FOREIGN KEY (`node_id`) REFERENCES `supply_node` (`id`),
  CONSTRAINT `FKq1ph3yojpbqs10aqpuggo40dg` FOREIGN KEY (`rule_id`) REFERENCES `risk_rule` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=31 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `risk_rule`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `risk_rule` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `alarm_level` enum('CRITICAL','HIGH','LOW','MEDIUM') COLLATE utf8mb4_unicode_ci NOT NULL,
  `enabled` bit(1) NOT NULL,
  `metric` varchar(40) COLLATE utf8mb4_unicode_ci NOT NULL,
  `name` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `operator` varchar(10) COLLATE utf8mb4_unicode_ci NOT NULL,
  `risk_type` enum('HUMIDITY','INVENTORY','REGIONAL_SUPPLY','TEMPERATURE','TRAFFIC','WEATHER') COLLATE utf8mb4_unicode_ci NOT NULL,
  `suggestion` varchar(300) COLLATE utf8mb4_unicode_ci NOT NULL,
  `threshold_text` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `threshold_value` decimal(12,2) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK6tbltopfyxt0b3ut0ynhfsjgq` (`name`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `supply_node`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `supply_node` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `address` varchar(200) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `capacity` decimal(12,2) DEFAULT NULL,
  `code` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL,
  `latitude` decimal(10,6) DEFAULT NULL,
  `longitude` decimal(10,6) DEFAULT NULL,
  `manager_name` varchar(40) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `name` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `phone` varchar(30) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `region` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` enum('NORMAL','OFFLINE','WARNING') COLLATE utf8mb4_unicode_ci NOT NULL,
  `type` enum('DISTRIBUTION','LOGISTICS','PROCESSING','WAREHOUSE') COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKfxr9l2wuj65cifyucdw1w2im8` (`code`),
  KEY `idx_node_region` (`region`)
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `sys_config`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_config` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `config_key` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `config_value` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL,
  `description` varchar(200) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `enabled` bit(1) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKellx5pgxddrdrfyvtfbgxccvl` (`config_key`)
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `sys_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `enabled` bit(1) NOT NULL,
  `password_hash` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `real_name` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `role` enum('ADMIN','DISPATCHER','NODE_MANAGER') COLLATE utf8mb4_unicode_ci NOT NULL,
  `username` varchar(40) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK51bvuyvihefoh4kp5syh2jpi4` (`username`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `traffic_data`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `traffic_data` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `congestion_level` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `recorded_at` datetime(6) NOT NULL,
  `road_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` enum('CLOSED','CONGESTED','NORMAL') COLLATE utf8mb4_unicode_ci NOT NULL,
  `route_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKlsl8208a8q4c2t3qd0p7oa0cg` (`route_id`),
  CONSTRAINT `FKlsl8208a8q4c2t3qd0p7oa0cg` FOREIGN KEY (`route_id`) REFERENCES `logistics_route` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=8 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `user_node`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_node` (
  `user_id` bigint NOT NULL,
  `node_id` bigint NOT NULL,
  PRIMARY KEY (`user_id`,`node_id`),
  KEY `FKhp7rsnx055bvcfux5rejjtwqb` (`node_id`),
  CONSTRAINT `FKgx6qxwar3c2tiylupke4htx2n` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`),
  CONSTRAINT `FKhp7rsnx055bvcfux5rejjtwqb` FOREIGN KEY (`node_id`) REFERENCES `supply_node` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `vehicle`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `vehicle` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `current_location` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `load_capacity` decimal(10,2) NOT NULL,
  `plate_number` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` enum('AVAILABLE','IN_TRANSIT','MAINTENANCE','OFFLINE') COLLATE utf8mb4_unicode_ci NOT NULL,
  `current_node_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKavfc6x9pcl38sop7lqocxppbb` (`plate_number`),
  KEY `FKaoy04u406ima2pel2hqv4lio1` (`current_node_id`),
  CONSTRAINT `FKaoy04u406ima2pel2hqv4lio1` FOREIGN KEY (`current_node_id`) REFERENCES `supply_node` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `weather_data`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `weather_data` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `disaster_type` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `published_at` datetime(6) NOT NULL,
  `rainfall` decimal(8,2) DEFAULT NULL,
  `region` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `warning_level` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `wind_level` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `wh_balance`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `wh_balance` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `min_stock` decimal(14,2) NOT NULL,
  `quantity` decimal(14,2) NOT NULL,
  `grain_id` bigint NOT NULL,
  `room_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK7l56k2yehnl5x525gprv9psi2` (`room_id`,`grain_id`),
  KEY `FKj6vomvitaklrh44whi6lvco89` (`grain_id`),
  CONSTRAINT `FKdjcuxi0dhbguegkf3e745qvin` FOREIGN KEY (`room_id`) REFERENCES `wh_room` (`id`),
  CONSTRAINT `FKj6vomvitaklrh44whi6lvco89` FOREIGN KEY (`grain_id`) REFERENCES `wh_grain` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `wh_batch`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `wh_batch` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `batch_no` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `production_date` date NOT NULL,
  `received_on` date NOT NULL,
  `received_quantity` decimal(14,2) NOT NULL,
  `remaining` decimal(14,2) NOT NULL,
  `grain_id` bigint NOT NULL,
  `room_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKs6p983d0a6vdibr9ivbmuiryx` (`room_id`,`grain_id`,`batch_no`),
  KEY `FK552uw6vuj97igktu0sqgu8u8a` (`grain_id`),
  CONSTRAINT `FK552uw6vuj97igktu0sqgu8u8a` FOREIGN KEY (`grain_id`) REFERENCES `wh_grain` (`id`),
  CONSTRAINT `FKdig2tvt6ml6y2o9w10b7vqyyq` FOREIGN KEY (`room_id`) REFERENCES `wh_room` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `wh_grain`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `wh_grain` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `name` varchar(40) COLLATE utf8mb4_unicode_ci NOT NULL,
  `remark` varchar(200) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `unit` varchar(10) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKq9nme0rr66657aobijo3kgl4s` (`code`),
  UNIQUE KEY `UKpoh3u5p8okd8nuuugyq10kpf7` (`name`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `wh_movement`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `wh_movement` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `batch_details` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `business_date` date NOT NULL,
  `delta` decimal(14,2) NOT NULL,
  `direction` varchar(24) COLLATE utf8mb4_unicode_ci NOT NULL,
  `document_no` varchar(48) COLLATE utf8mb4_unicode_ci NOT NULL,
  `operator_name` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `remark` varchar(300) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `request_key` varchar(96) COLLATE utf8mb4_unicode_ci NOT NULL,
  `grain_id` bigint NOT NULL,
  `room_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKh28bujrer8qv0try7xxfbvtrj` (`document_no`),
  UNIQUE KEY `UK9r05igliq8ukmtlfrwxffy3q1` (`request_key`),
  KEY `FKg0i7xyvdlni4ofpkxlgum8bax` (`grain_id`),
  KEY `FK9jhbjbc4q7mogllqir5kpgire` (`room_id`),
  CONSTRAINT `FK9jhbjbc4q7mogllqir5kpgire` FOREIGN KEY (`room_id`) REFERENCES `wh_room` (`id`),
  CONSTRAINT `FKg0i7xyvdlni4ofpkxlgum8bax` FOREIGN KEY (`grain_id`) REFERENCES `wh_grain` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `wh_outbound`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `wh_outbound` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `business_date` date NOT NULL,
  `document_no` varchar(48) COLLATE utf8mb4_unicode_ci NOT NULL,
  `quantity` decimal(14,2) NOT NULL,
  `remark` varchar(300) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `request_key` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `requested_by` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `review_note` varchar(300) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `reviewed_at` datetime(6) DEFAULT NULL,
  `reviewed_by` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `grain_id` bigint NOT NULL,
  `room_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK7s6dfy3fv6ilcrlwcsv3hjhnq` (`document_no`),
  UNIQUE KEY `UKnmprf829wlkceyoycegxiixfa` (`request_key`),
  KEY `FKaqego1h5ie4hdq3mcaiflq73r` (`grain_id`),
  KEY `FKng8dd5thhp15wu907ax9w3sim` (`room_id`),
  CONSTRAINT `FKaqego1h5ie4hdq3mcaiflq73r` FOREIGN KEY (`grain_id`) REFERENCES `wh_grain` (`id`),
  CONSTRAINT `FKng8dd5thhp15wu907ax9w3sim` FOREIGN KEY (`room_id`) REFERENCES `wh_room` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `wh_reading`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `wh_reading` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `humidity` decimal(6,2) NOT NULL,
  `operator_name` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `recorded_at` datetime(6) NOT NULL,
  `temperature` decimal(6,2) NOT NULL,
  `room_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK7d9xoodkpv2oq7g2kbbpb8meg` (`room_id`),
  CONSTRAINT `FK7d9xoodkpv2oq7g2kbbpb8meg` FOREIGN KEY (`room_id`) REFERENCES `wh_room` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `wh_room`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `wh_room` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `capacity` decimal(14,2) NOT NULL,
  `code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `max_humidity` decimal(6,2) NOT NULL,
  `max_temperature` decimal(6,2) NOT NULL,
  `name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `warehouse_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKduu8lqw62kjyq2m0e7hai3n9w` (`code`),
  KEY `FKp59wfh29v8yg814qwm4ss85ol` (`warehouse_id`),
  CONSTRAINT `FKp59wfh29v8yg814qwm4ss85ol` FOREIGN KEY (`warehouse_id`) REFERENCES `supply_node` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `wh_transfer`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `wh_transfer` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `business_date` date NOT NULL,
  `document_no` varchar(48) COLLATE utf8mb4_unicode_ci NOT NULL,
  `operator_name` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `quantity` decimal(14,2) NOT NULL,
  `remark` varchar(300) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `request_key` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `grain_id` bigint NOT NULL,
  `source_room_id` bigint NOT NULL,
  `target_room_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKeuj0e6v8yqsgjngpcam2qd2y2` (`document_no`),
  UNIQUE KEY `UKn2e2445g58lam1bymnai5viq3` (`request_key`),
  KEY `FKck89xxrc3ibeqfgeak4u5svdb` (`grain_id`),
  KEY `FK9pjrdb2vsc2m985preog32vj8` (`source_room_id`),
  KEY `FK38xa19d06qgxeciusa0u1hw0i` (`target_room_id`),
  CONSTRAINT `FK38xa19d06qgxeciusa0u1hw0i` FOREIGN KEY (`target_room_id`) REFERENCES `wh_room` (`id`),
  CONSTRAINT `FK9pjrdb2vsc2m985preog32vj8` FOREIGN KEY (`source_room_id`) REFERENCES `wh_room` (`id`),
  CONSTRAINT `FKck89xxrc3ibeqfgeak4u5svdb` FOREIGN KEY (`grain_id`) REFERENCES `wh_grain` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

