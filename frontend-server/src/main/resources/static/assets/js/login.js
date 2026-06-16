//  用户登录操作
layui.form.on('submit(userLogins)', function (res) {
    var formVal = res.field  //{phone:13088889999,passWord:123456}
    var currentParams = {
        phone: formVal.phone,
        password: formVal.passWord
    }
    //?phone=13088889999&passWord=123456
    // @RequestBody  @ResponseBody
    // js false: null,false,undefined
    if(!window.localStorage){
        alert("浏览器不支持localStorage");
        return false;
    }else {
        ajaxHttp({
            url: '/uaa/token',
            type: 'POST',
            data: JSON.stringify(currentParams),
        }, function(params){
            window.localStorage.setItem("token",params.data.token);
            window.localStorage.setItem("userInfo",JSON.stringify(params.data.userInfo));
            window.location.href = "/index.html";
        });
    }
    return false;
})