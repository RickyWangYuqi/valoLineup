package cn.valolineup.interaction.mapper;

import cn.valolineup.interaction.entity.CollectionItemEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;

public interface CollectionItemMapper extends BaseMapper<CollectionItemEntity> {

    /** 收藏明细用物理删除：唯一键 (collection_id, lineup_id) 与逻辑删除叠加会导致无法重新收藏 */
    @Delete("DELETE FROM t_collection_item WHERE id = #{id}")
    int hardDelete(@Param("id") Long id);
}