package cn.valolineup.lineup.config;

import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRule;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRuleManager;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * 本地规则：应用启动即生效，同时在 Sentinel Dashboard（8089）可见、可改。
 * - lineupDetail：QPS 2 的流控，防热点点位把数据库打穿
 * - catalogLookup：异常比例 50% 的熔断，字典服务不可用时快速失败而不是每次等超时
 */
@Configuration
public class SentinelRuleConfig {

    private static final Logger log = LoggerFactory.getLogger(SentinelRuleConfig.class);

    @PostConstruct
    public void init() {
        List<FlowRule> flow = new ArrayList<>();
        FlowRule detail = new FlowRule("lineupDetail");
        detail.setGrade(RuleConstant.FLOW_GRADE_QPS);
        detail.setCount(2);
        flow.add(detail);
        FlowRuleManager.loadRules(flow);

        List<DegradeRule> degrade = new ArrayList<>();
        DegradeRule lookup = new DegradeRule("catalogLookup");
        lookup.setGrade(RuleConstant.DEGRADE_GRADE_EXCEPTION_RATIO);
        lookup.setCount(0.5);
        lookup.setMinRequestAmount(2);
        lookup.setTimeWindow(10);
        degrade.add(lookup);
        DegradeRuleManager.loadRules(degrade);

        log.info("[sentinel] flow rules={}, degrade rules={}", flow.size(), degrade.size());
    }
}
