-- MySQL 8.0.16+ initial schema. Run only when all four tables are absent.
SET NAMES utf8mb4;

CREATE TABLE `sensitive_category` (
  `id_` VARCHAR(36) NOT NULL COMMENT '编码（系统生成的唯一标识）',
  `delete_flag` INT NOT NULL DEFAULT 0 COMMENT '删除状态（物理删除，恒为0，供框架逻辑删除条件使用）',
  `created_` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（系统自动生成）',
  `modified_` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '修改时间（系统自动维护）',
  `created_id` VARCHAR(36) NULL COMMENT '创建人（关联用户标识，系统自动填充）',
  `modified_id` VARCHAR(36) NULL COMMENT '修改人（关联用户标识，系统自动填充）',
  `version_` INT NOT NULL DEFAULT 1 COMMENT '数据版本（乐观锁版本，初始为1，更新时递增）',
  `sort_` INT NULL COMMENT '排序',
  `state_` INT NOT NULL DEFAULT 1 COMMENT '启用状态（1：启用，0：停用）',
  `code_` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '分类编码（精确唯一）',
  `name_` VARCHAR(128) NOT NULL COMMENT '分类名称',
  `notes_` VARCHAR(1000) NULL COMMENT '备注',
  PRIMARY KEY (`id_`),
  UNIQUE KEY `uk_sensitive_category_code` (`code_`),
  KEY `idx_sensitive_category_state` (`state_`, `sort_`),
  CONSTRAINT `ck_sensitive_category_flags` CHECK (`delete_flag` = 0 AND `state_` IN (0,1)),
  CONSTRAINT `ck_sensitive_category_version` CHECK (`version_` >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='敏感词分类管理（维护敏感词分类、启用状态和显示顺序）';

CREATE TABLE `sensitive_word` (
  `id_` VARCHAR(36) NOT NULL COMMENT '编码（系统生成的唯一标识）',
  `delete_flag` INT NOT NULL DEFAULT 0 COMMENT '删除状态（物理删除，恒为0，供框架逻辑删除条件使用）',
  `created_` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（系统自动生成）',
  `modified_` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '修改时间（系统自动维护）',
  `created_id` VARCHAR(36) NULL COMMENT '创建人（关联用户标识，系统自动填充）',
  `modified_id` VARCHAR(36) NULL COMMENT '修改人（关联用户标识，系统自动填充）',
  `version_` INT NOT NULL DEFAULT 1 COMMENT '数据版本（乐观锁版本，初始为1，更新时递增）',
  `state_` INT NOT NULL DEFAULT 1 COMMENT '启用状态（1：启用，0：停用）',
  `word_` VARCHAR(256) COLLATE utf8mb4_bin NOT NULL COMMENT '敏感词（去除首尾空白后的词面，精确唯一）',
  `category_id` VARCHAR(36) NULL COMMENT '所属分类（关联敏感词分类标识，空值表示未分类，不建物理外键）',
  `strategy_` VARCHAR(16) COLLATE utf8mb4_bin NULL COMMENT '处理策略（空值：继承全局，BLOCK：阻断，CONFIRM：确认后放行，REPLACE：替换后保存，WARN：告警放行）',
  `notes_` VARCHAR(1000) NULL COMMENT '备注',
  PRIMARY KEY (`id_`),
  UNIQUE KEY `uk_sensitive_word_word` (`word_`),
  KEY `idx_sensitive_word_category` (`category_id`),
  KEY `idx_sensitive_word_state` (`state_`),
  CONSTRAINT `ck_sensitive_word_flags` CHECK (`delete_flag` = 0 AND `state_` IN (0,1)),
  CONSTRAINT `ck_sensitive_word_version` CHECK (`version_` >= 1),
  CONSTRAINT `ck_sensitive_word_strategy` CHECK (`strategy_` IS NULL OR `strategy_` IN ('BLOCK','CONFIRM','REPLACE','WARN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='敏感词管理（维护词条、所属分类、启用状态及命中处理策略）';

CREATE TABLE `sensitive_hit_log` (
  `id_` VARCHAR(36) NOT NULL COMMENT '编码（系统生成的审计记录唯一标识）',
  `created_` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '检测时间（系统自动生成）',
  `created_id` VARCHAR(36) NULL COMMENT '操作人（检测事件操作者标识，系统自动填充）',
  `tenant_id` VARCHAR(36) NULL COMMENT '所属租户（系统自动填充，非租户环境为空）',
  `operation_key_` VARCHAR(256) NOT NULL COMMENT '操作标识（@SensitiveWrite.operationKey）',
  `entity_type_` VARCHAR(256) NOT NULL COMMENT '实体类型（受检业务实体类全名）',
  `entity_id_` VARCHAR(36) NULL COMMENT '业务记录（单条写入的记录标识，批量为空）',
  `record_count_` INT NOT NULL COMMENT '受检记录数（单条为1）',
  `decision_` VARCHAR(32) COLLATE utf8mb4_bin NOT NULL COMMENT '检测决策（BLOCK：阻断，NEED_CONFIRM：待确认，REPLACEMENT_REJECTED：替换失败，ALLOW：放行）',
  `confirmed_` INT NOT NULL DEFAULT 0 COMMENT '是否已确认（1：用户确认后放行）',
  `replaced_` INT NOT NULL DEFAULT 0 COMMENT '是否已替换（1：执行了替换后保存）',
  `hit_count_` INT NOT NULL COMMENT '命中总数',
  `details_truncated_` INT NOT NULL DEFAULT 0 COMMENT '明细是否截断（0：完整，1：截断）',
  PRIMARY KEY (`id_`),
  KEY `idx_sensitive_hit_created` (`created_`, `id_`),
  KEY `idx_sensitive_hit_user` (`created_id`, `created_`),
  CONSTRAINT `ck_sensitive_hit_decision` CHECK (`decision_` IN ('BLOCK','NEED_CONFIRM','REPLACEMENT_REJECTED','ALLOW')),
  CONSTRAINT `ck_sensitive_hit_flags` CHECK (`confirmed_` IN (0,1) AND `replaced_` IN (0,1) AND `details_truncated_` IN (0,1) AND `record_count_` >= 1 AND `hit_count_` >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='敏感内容检测审计（记录有命中的检测事件，不保存提交原文）';

CREATE TABLE `sensitive_hit_log_detail` (
  `id_` VARCHAR(36) NOT NULL COMMENT '编码（系统生成的审计明细唯一标识）',
  `created_` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（系统自动生成）',
  `log_id_` VARCHAR(36) NOT NULL COMMENT '审计记录（关联审计主表标识，不建物理外键）',
  `detail_seq_` INT NOT NULL COMMENT '明细序号（同一审计记录内从0开始）',
  `batch_index_` INT NOT NULL COMMENT '批次下标（单条为0）',
  `field_path_` VARCHAR(512) NOT NULL COMMENT '字段路径（受检实体属性名）',
  `field_label_` VARCHAR(256) NULL COMMENT '字段名称（页面展示名称）',
  `word_id_` VARCHAR(36) NOT NULL COMMENT '命中词条（词条标识，词条删除后保留）',
  `word_` VARCHAR(256) COLLATE utf8mb4_bin NOT NULL COMMENT '命中词面（命中时的词条内容）',
  `strategy_` VARCHAR(16) COLLATE utf8mb4_bin NOT NULL COMMENT '处理策略（最终策略：BLOCK/CONFIRM/REPLACE/WARN）',
  `start_offset_` INT NOT NULL COMMENT '命中起点（原文UTF-16偏移，左闭）',
  `end_offset_` INT NOT NULL COMMENT '命中终点（原文UTF-16偏移，右开）',
  PRIMARY KEY (`id_`),
  UNIQUE KEY `uk_sensitive_detail_seq` (`log_id_`, `detail_seq_`),
  CONSTRAINT `ck_sensitive_detail_positions` CHECK (`detail_seq_` >= 0 AND `batch_index_` >= 0 AND `start_offset_` >= 0 AND `end_offset_` > `start_offset_`),
  CONSTRAINT `ck_sensitive_detail_strategy` CHECK (`strategy_` IN ('BLOCK','CONFIRM','REPLACE','WARN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='敏感词命中明细（记录命中字段、词条、策略及原文位置）';
