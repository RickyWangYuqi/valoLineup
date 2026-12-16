-- 只用于本机可丢弃的演示库。先在积分中心打开一次该账号，再查出用户编号和当前余额。
-- 复制本文件后只改下面四项。默认值不会加分。一次只执行一个批次，不要用 --force。
SET @uid = NULL;       -- 用户编号，非积分账户编号
SET @before = NULL;    -- 原可用积分，须与刚查到的余额相同
SET @add = 0;          -- 只补差额，本脚本自限 1 到 1000 分
SET @batch = '';       -- 本场唯一标记，例 demo-1216-a
START TRANSACTION;
SET @aid = NULL;
-- 锁定一个启用中的普通演示账号，拒绝管理员、已删除账号和余额不符的操作。
SELECT a.id INTO @aid
FROM valo_user.t_points_account a JOIN valo_user.t_user u ON u.id=a.user_id
WHERE u.id=@uid AND u.role='creator' AND u.status=1 AND u.deleted=0
  AND a.deleted=0 AND a.balance=@before AND @add BETWEEN 1 AND 1000
  AND @add=FLOOR(@add) AND @batch REGEXP '^demo-[A-Za-z0-9-]{1,48}$' FOR UPDATE;
-- 查重与改余额在同一事务内。重复批次或条件不符时，两处均不写入。
UPDATE valo_user.t_points_account
SET balance=balance+@add, total_earned=total_earned+@add, version=version+1
WHERE id=@aid AND balance=@before
  AND NOT EXISTS (SELECT 1 FROM valo_user.t_points_record WHERE account_id=@aid AND ref_id=@batch);
SET @changed = ROW_COUNT();
INSERT INTO valo_user.t_points_record(account_id,change_amount,source,ref_id,balance_after)
SELECT id,@add,'演示补分',@batch,balance FROM valo_user.t_points_account WHERE id=@aid AND @changed=1;
SET @written = ROW_COUNT();
SELECT @changed AS updated_accounts, @written AS new_records, @aid AS account_id;
-- 默认回滚。手工逐句执行时，只有两项都是 1 且没有报错，才可改为执行 COMMIT。
-- 若报错或结果不是 1、1，立即回滚，停止执行。
ROLLBACK;
SELECT balance,total_earned,version FROM valo_user.t_points_account WHERE user_id=@uid AND deleted=0;
SELECT change_amount,source,ref_id,balance_after FROM valo_user.t_points_record
WHERE account_id=@aid AND ref_id=@batch;
