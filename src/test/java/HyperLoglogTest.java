import com.hmdp.HmDianPingApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import javax.annotation.Resource;

@SpringBootTest(classes = HmDianPingApplication.class)
public class HyperLoglogTest {
    @Resource
    private StringRedisTemplate stringRedisTemplate;


}
