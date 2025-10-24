文档目的：
方便机器人安卓原生与 webview网页团队之间的数据交互，特制定该接口文档

交互实现：
1、实现webview调用原生方法：
参考deepseek 的方式，如果能在android原生传指定方法给html 的话，那只需要定义一个公共调用方法即可，如：html 中调用 androidFunction(param json) ，能将 json 参数传给 android 内部，通知 android 执行即可。
安卓端只需要解析 json ，执行相应逻辑，并返回结果，结果也都是 json 格式。

json 格式：
{
"cmd" : "saveToken",
"data": 
    {
	"token": "afsdfasdfasdfadf"
    }
}

相应解释：
cmd : 执行的命令
data: 每个命令传递的不同参数。

2、android 原生通知 webview
一种是直接打开 url ，在url 中传参数；
一种是 webview 中定义一个通用方法，负责接受参数；

接口列表：
一、登录注册接口 
a . webview 完成登录之后调用
{
"cmd" : "saveToken",
"data": 
    {
	"token": "afsdfasdfasdfadf"
    }
}


b . 返回结果：
{
"code": 1,
"data": {}
}

二、遥控机器人（不一定好处理，因为可能要长按等操作）

三、读取设备信息（如电量、android_id 等）
