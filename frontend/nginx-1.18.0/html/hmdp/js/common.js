// let commonURL = "http://192.168.50.115:8081";
let commonURL = "/api";
// 设置后台服务地址
axios.defaults.baseURL = commonURL;
axios.defaults.timeout = 2000;

// 并发场景：只允许“一个 refresh 在进行”，其它请求等待它完成
let refreshInFlight = null;
const REFRESH_WINDOW_SECONDS = 300; // 距离过期剩余不足该时间时触发刷新

function getToken() {
  return sessionStorage.getItem("token");
}

function setToken(token) {
  if (token) sessionStorage.setItem("token", token);
  else sessionStorage.removeItem("token");
}

// JWT 的 exp 是 seconds since epoch（JJWT 默认会这么生成）
function getJwtExpSeconds(token) {
  try {
    const parts = token.split(".");
    if (!parts || parts.length !== 3) return null;
    const payload = parts[1].replace(/-/g, "+").replace(/_/g, "/");
    const jsonStr = decodeURIComponent(
      atob(payload)
        .split("")
        .map(c => "%" + ("00" + c.charCodeAt(0).toString(16)).slice(-2))
        .join("")
    );
    const payloadObj = JSON.parse(jsonStr);
    return payloadObj.exp || null;
  } catch (e) {
    return null;
  }
}

function shouldRefresh(token) {
  const expSeconds = getJwtExpSeconds(token);
  if (!expSeconds) return false;
  const nowSeconds = Math.floor(Date.now() / 1000);
  // 已经过期：此时刷新也不一定能成功（后端会校验 exp）
  if (expSeconds <= nowSeconds) return false;
  return expSeconds - nowSeconds <= REFRESH_WINDOW_SECONDS;
}

// 用独立 axios client 发 refresh，避免触发下面 request interceptor 导致递归
const refreshClient = axios.create({
  baseURL: commonURL,
  timeout: 2000
});

function refreshJwtOnce() {
  if (refreshInFlight) return refreshInFlight;

  const oldToken = getToken();
  if (!oldToken) return null;
  if (!shouldRefresh(oldToken)) return Promise.resolve(oldToken);

  refreshInFlight = refreshClient
    .post("/user/token/refresh", {}, { headers: { authorization: oldToken } })
    .then(res => {
      const body = res && res.data;
      if (!body || body.success !== true) {
        throw new Error((body && body.errorMsg) || "token refresh failed");
      }
      const newToken = body.data;
      if (newToken) setToken(newToken);
      return newToken;
    })
    .catch(err => {
      setToken(null);
      setTimeout(() => {
        location.href = "/login.html"
      }, 200);
      throw err;
    })
    .finally(() => {
      refreshInFlight = null;
    });

  return refreshInFlight;
}

// request拦截器：确保每次请求都带“最新的 token”
axios.interceptors.request.use(
  async config => {
    try {
      const url = config.url || "";
      // 刷新接口本身不需要触发二次 refresh
      if (url.includes("/user/token/refresh")) {
        const t = getToken();
        if (t) config.headers['authorization'] = t;
        return config;
      }

      const t = getToken();
      if (t) {
        // 并发：同一时间多个请求进来，只会有一个真正发 refresh，其它等待 refreshInFlight 结束
        if (shouldRefresh(t)) {
          await refreshJwtOnce();
        }
        const latestToken = getToken();
        if (latestToken) config.headers['authorization'] = latestToken;
      }
      return config;
    } catch (e) {
      return Promise.reject(e);
    }
  },
  error => {
    console.log(error)
    return Promise.reject(error)
  }
);

axios.interceptors.response.use(function (response) {
  // 判断执行结果
  if (!response.data.success) {
    return Promise.reject(response.data.errorMsg)
  }
  return response.data;
}, function (error) {
  // 一般是服务端异常或者网络异常
  console.log(error)
  if(error && error.response && error.response.status == 401){
    setToken(null);
    // 未登录，跳转
    setTimeout(() => {
      location.href = "/login.html"
    }, 200);
    return Promise.reject("请先登录");
  }
  return Promise.reject("服务器异常");
});
axios.defaults.paramsSerializer = function(params) {
  let p = "";
  Object.keys(params).forEach(k => {
    if(params[k]){
      p = p + "&" + k + "=" + params[k]
    }
  })
  return p;
}
const util = {
  commonURL,
  getUrlParam(name) {
    let reg = new RegExp("(^|&)" + name + "=([^&]*)(&|$)", "i");
    let r = window.location.search.substr(1).match(reg);
    if (r != null) {
      return decodeURI(r[2]);
    }
    return "";
  },
  formatPrice(val) {
    if (typeof val === 'string') {
      if (isNaN(val)) {
        return null;
      }
      // 价格转为整数
      const index = val.lastIndexOf(".");
      let p = "";
      if (index < 0) {
        // 无小数
        p = val + "00";
      } else if (index === p.length - 2) {
        // 1位小数
        p = val.replace("\.", "") + "0";
      } else {
        // 2位小数
        p = val.replace("\.", "")
      }
      return parseInt(p);
    } else if (typeof val === 'number') {
      if (!val) {
        return null;
      }
      const s = val + '';
      if (s.length === 0) {
        return "0.00";
      }
      if (s.length === 1) {
        return "0.0" + val;
      }
      if (s.length === 2) {
        return "0." + val;
      }
      const i = s.indexOf(".");
      if (i < 0) {
        return s.substring(0, s.length - 2) + "." + s.substring(s.length - 2)
      }
      const num = s.substring(0, i) + s.substring(i + 1);
      if (i === 1) {
        // 1位整数
        return "0.0" + num;
      }
      if (i === 2) {
        return "0." + num;
      }
      if (i > 2) {
        return num.substring(0, i - 2) + "." + num.substring(i - 2)
      }
    }
  }
}
