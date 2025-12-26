const TOKEN_KEY = "rent_house_token";
const USER_KEY = "rent_house_user";

// Token 操作
export function getToken() {
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token) {
  return localStorage.setItem(TOKEN_KEY, token);
}

export function removeToken() {
  return localStorage.removeItem(TOKEN_KEY);
}

// 用户信息操作
export function getUser() {
  const user = localStorage.getItem(USER_KEY);
  if (!user || user === "undefined") {
    return null;
  }
  try {
    return JSON.parse(user);
  } catch (e) {
    console.error("Error parsing user info:", e);
    removeUser();
    return null;
  }
}

export function setUser(user) {
  return localStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function removeUser() {
  return localStorage.removeItem(USER_KEY);
}

// 清除所有登录信息
export function clearAuth() {
  removeToken();
  removeUser();
}
