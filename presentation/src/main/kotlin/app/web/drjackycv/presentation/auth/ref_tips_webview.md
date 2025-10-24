在 Android 中实现与 WebView 的数据交互有多种方式。下面我为你详细介绍几种主流方法，并提供一个完整的登录 token 传递示例。

## 方法一：使用 JavaScript 接口（最常用）

### 1. Android 端实现

```java
public class WebViewActivity extends AppCompatActivity {

    private WebView webView;
    private static final String TAG = "WebViewActivity";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_web_view);

        initWebView();
        loadLoginPage();
    }

    private void initWebView() {
        webView = findViewById(R.id.webView);
        
        // 启用 JavaScript
        WebSettings webSettings = webView.getSettings();
        webSettings.setJavaScriptEnabled(true);
        
        // 添加 JavaScript 接口
        webView.addJavascriptInterface(new WebAppInterface(this), "Android");
        
        // 设置 WebViewClient 来处理页面加载
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                // 页面加载完成
            }
        });
    }

    private void loadLoginPage() {
        // 加载登录页面（可以是本地页面或远程 URL）
        webView.loadUrl("file:///android_asset/login.html");
        // 或者加载远程页面
        // webView.loadUrl("https://your-domain.com/login");
    }

    // JavaScript 接口类
    public static class WebAppInterface {
        private Context context;

        WebAppInterface(Context context) {
            this.context = context;
        }

        // 暴露给 JavaScript 的方法
        @JavascriptInterface
        public void onLoginSuccess(String token) {
            Log.d(TAG, "Received token: " + token);
            
            // 保存 token
            saveToken(token);
            
            // 可以在这里跳转到其他页面或执行其他操作
            if (context instanceof Activity) {
                ((Activity) context).runOnUiThread(() -> {
                    Toast.makeText(context, "登录成功！", Toast.LENGTH_SHORT).show();
                });
            }
        }
        
        @JavascriptInterface
        public void onLoginFailure(String error) {
            Log.e(TAG, "Login failed: " + error);
            if (context instanceof Activity) {
                ((Activity) context).runOnUiThread(() -> {
                    Toast.makeText(context, "登录失败: " + error, Toast.LENGTH_SHORT).show();
                });
            }
        }

        private void saveToken(String token) {
            SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
            SharedPreferences.Editor editor = preferences.edit();
            editor.putString("auth_token", token);
            editor.apply();
            
            Log.d(TAG, "Token saved successfully");
        }
    }
}
```

### 2. HTML 登录页面（assets/login.html）

```html
<!DOCTYPE html>
<html>
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>登录</title>
    <style>
        body {
            font-family: Arial, sans-serif;
            max-width: 400px;
            margin: 0 auto;
            padding: 20px;
        }
        .form-group {
            margin-bottom: 15px;
        }
        label {
            display: block;
            margin-bottom: 5px;
        }
        input {
            width: 100%;
            padding: 8px;
            border: 1px solid #ddd;
            border-radius: 4px;
            box-sizing: border-box;
        }
        button {
            width: 100%;
            padding: 10px;
            background-color: #007bff;
            color: white;
            border: none;
            border-radius: 4px;
            cursor: pointer;
        }
        button:hover {
            background-color: #0056b3;
        }
    </style>
</head>
<body>
    <h2>用户登录</h2>
    <form id="loginForm">
        <div class="form-group">
            <label for="username">用户名:</label>
            <input type="text" id="username" name="username" required>
        </div>
        <div class="form-group">
            <label for="password">密码:</label>
            <input type="password" id="password" name="password" required>
        </div>
        <button type="submit">登录</button>
    </form>

    <script>
        document.getElementById('loginForm').addEventListener('submit', function(e) {
            e.preventDefault();
            
            const username = document.getElementById('username').value;
            const password = document.getElementById('password').value;
            
            // 模拟登录请求
            simulateLogin(username, password);
        });

        function simulateLogin(username, password) {
            // 这里应该是实际的登录 API 调用
            // 模拟网络延迟
            setTimeout(() => {
                if (username && password) {
                    // 模拟登录成功，生成 token
                    const token = generateToken(username);
                    
                    // 调用 Android 方法传递 token
                    if (window.Android && window.Android.onLoginSuccess) {
                        window.Android.onLoginSuccess(token);
                    } else {
                        alert('Android 接口未就绪');
                    }
                } else {
                    // 登录失败
                    if (window.Android && window.Android.onLoginFailure) {
                        window.Android.onLoginFailure('用户名或密码错误');
                    } else {
                        alert('登录失败: 用户名或密码错误');
                    }
                }
            }, 1000);
        }

        function generateToken(username) {
            // 实际项目中应该从服务器获取 token
            // 这里模拟生成 token
            const timestamp = new Date().getTime();
            return 'token_' + username + '_' + timestamp;
        }
    </script>
</body>
</html>
```

## 方法二：使用 URL Scheme

### Android 端修改 WebViewClient

```java
webView.setWebViewClient(new WebViewClient() {
    @Override
    public boolean shouldOverrideUrlLoading(WebView view, String url) {
        if (url.startsWith("android://")) {
            // 解析 URL 参数
            Uri uri = Uri.parse(url);
            if ("login_success".equals(uri.getHost())) {
                String token = uri.getQueryParameter("token");
                if (token != null) {
                    saveToken(token);
                    Toast.makeText(WebViewActivity.this, "登录成功！", Toast.LENGTH_SHORT).show();
                }
            }
            return true; // 拦截此 URL，不加载
        }
        return super.shouldOverrideUrlLoading(view, url);
    }
});
```

### HTML 中的调用方式

```javascript
// 登录成功后重定向
window.location.href = "android://login_success?token=" + encodeURIComponent(token);
```

## 方法三：使用 evaluateJavascript（Android 调用 JS）

如果需要从 Android 调用 JavaScript 方法：

```java
// 调用 JavaScript 函数
private void callJavaScriptFunction() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
        webView.evaluateJavascript("javascript:yourJavaScriptFunction('参数')", new ValueCallback<String>() {
            @Override
            public void onReceiveValue(String value) {
                // JavaScript 返回值
                Log.d(TAG, "JS返回值: " + value);
            }
        });
    } else {
        webView.loadUrl("javascript:yourJavaScriptFunction('参数')");
    }
}
```

## 布局文件

```xml
<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:orientation="vertical">

    <WebView
        android:id="@+id/webView"
        android:layout_width="match_parent"
        android:layout_height="match_parent" />

</LinearLayout>
```

## 权限配置

在 `AndroidManifest.xml` 中添加网络权限（如果需要加载远程页面）：

```xml
<uses-permission android:name="android.permission.INTERNET" />
```

## 安全注意事项

1. **API 级别限制**：`@JavascriptInterface` 要求 API 级别 17+
2. **安全性**：只暴露必要的方法给 JavaScript
3. **输入验证**：对所有从 JavaScript 接收的数据进行验证
4. **HTTPS**：生产环境建议使用 HTTPS

## 完整流程总结

1. **Android 端**：创建 WebView 并添加 JavaScript 接口
2. **HTML 端**：在登录成功后调用 Android 接口方法
3. **数据传递**：通过参数将 token 传递给 Android
4. **数据存储**：Android 端接收并保存 token

这种方法提供了安全可靠的数据交互机制，适用于大多数登录场景。