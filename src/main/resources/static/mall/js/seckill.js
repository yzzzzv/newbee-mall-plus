// 存放主要交换逻辑js代码
// javascript 模块化
var seckill = {
    // 封装秒杀相关 ajax 的 url
    URL: {
        basePath: function () {
            return _ctx;
        },
        now: function () {
            return seckill.URL.basePath() + 'seckill/time/now';
        },
        exposer: function (seckillId) {
            return seckill.URL.basePath() + 'seckill/' + seckillId + '/exposer';
        },
        checkStock: function (seckillId) {
            return seckill.URL.basePath() + 'seckill/' + seckillId + '/checkStock';
        },
        execution: function (seckillId, userId, md5) {
            return seckill.URL.basePath() + 'seckillExecution/' + seckillId + '/' + userId + '/' + md5;
        },
        executionAsync: function (seckillId, userId, token, randomKey) {
            return seckill.URL.basePath() + 'seckillExecution/' + seckillId + '/' + userId + '/' + token + '/' + randomKey;
        },
        result: function (seckillId, userId) {
            return seckill.URL.basePath() + 'seckill/result/' + seckillId + '/' + userId;
        },
        settle: function (seckillSuccessId, userId, md5) {
            return seckill.URL.basePath() + 'saveSeckillOrder/' + seckillSuccessId + '/' + userId + '/' + md5;
        }
    },
    // 处理秒杀逻辑
    handleSeckill: function (seckillId, node) {
        setInterval(function () {
            seckill.checkStock(seckillId);
        }, 500);
        // 获取秒杀地址，控制显示逻辑，执行秒杀
        // node.hide().html('<button class="btn btn-primary btn-lg" id="killBtn">开始秒杀</button>');
        node.html('秒杀进行中');
        console.log('exposerUrl=' + seckill.URL.exposer(seckillId));
        $.post(seckill.URL.exposer(seckillId), {}, function (result) {
            // 在回调函数中，执行交互流程
            if (result['resultCode'] == 200) {
                var exposer = result['data'];
                if (exposer['seckillStatusEnum'] == "START") {
                    // 开启秒杀
                    var token = exposer['token'];
                    var randomKey = exposer['randomKey'];
                    var killUrl = seckill.URL.executionAsync(seckillId, userId, token, randomKey);
                    console.log('killUrl=' + killUrl);
                    $('#killBtn').one('click', function () {
                        if (!userId) {
                            swal('请先登陆', {
                                icon: "error",
                            });
                            return;
                        }
                        // 执行秒杀请求（异步 MQ）
                        // 1.先禁用按钮
                        $(this).addClass('disabled');
                        // 2.发送秒杀请求
                        $.post(killUrl, {}, function (result) {
                            if (result['resultCode'] == 200) {
                                var seckillResult = result['data'];
                                // 判断是否排队中
                                if (seckillResult['md5'] === 'QUEUEING') {
                                    // 显示排队中弹窗
                                    swal({
                                        title: "正在排队中...",
                                        text: "系统正在处理您的秒杀请求，请稍候",
                                        icon: "info",
                                        button: false,
                                        closeOnClickOutside: false
                                    });
                                    
                                    // 开始轮询结果
                                    seckill.pollResult(seckillId, userId);
                                } else {
                                    // 直接成功（兼容旧逻辑）
                                    var seckillSuccessId = seckillResult['seckillSuccessId'];
                                    var md5 = seckillResult['md5'];
                                    var settleUrl = seckill.URL.settle(seckillSuccessId, userId, md5);
                                    location.href = settleUrl;
                                }
                            } else {
                                swal(result['message'], {
                                    icon: "error",
                                });
                                $('#killBtn').removeClass('disabled');
                            }
                        });
                    });
                    // node.show();
                    $('#killBtn').attr('disabled', false);
                } else if (exposer['seckillStatusEnum'] == "STARTED_SHORTAGE_STOCK") {
                    $('#killBtn').attr('disabled', true);
                } else {
                    // 未开启秒杀
                    var now = exposer['now'];
                    var start = exposer['start'];
                    var end = exposer['end'];
                    // 重新计算计时逻辑
                    seckill.countdown(seckillId, now, start, end);
                }
            } else {
                console.log('result=' + result);
            }
        });
    },

    // 轮询秒杀结果
    pollResult: function (seckillId, userId) {
        var pollTimer = setInterval(function () {
            $.get(seckill.URL.result(seckillId, userId), {}, function (result) {
                if (result['resultCode'] == 200) {
                    var data = result['data'];
                    var status = data['status'];
                    
                    if (status === 'SUCCESS') {
                        // 秒杀成功，停止轮询
                        clearInterval(pollTimer);
                        swal.close();
                        
                        // 跳转到订单确认页
                        var settleUrl = seckill.URL.settle(data['successId'], userId, data['md5']);
                        location.href = settleUrl;
                        
                    } else if (status === 'FAIL') {
                        // 秒杀失败，停止轮询
                        clearInterval(pollTimer);
                        swal.close();
                        
                        swal({
                            title: "很遗憾！",
                            text: data['message'] || "秒杀失败",
                            icon: "error"
                        }).then(function () {
                            $('#killBtn').removeClass('disabled');
                        });
                        
                    } else if (status === 'QUEUEING') {
                        // 继续排队中，更新提示
                        console.log('继续排队中...');
                    }
                } else {
                    console.log('轮询失败：' + result['message']);
                }
            }).fail(function () {
                console.log('轮询请求失败');
            });
        }, 2000); // 每 2 秒轮询一次
    },

    // 检查秒杀商品库存
    checkStock: function (seckillId) {
        $.post(seckill.URL.checkStock(seckillId), {}, function (result) {
            if (result['resultCode'] != 200) {
                $('#killBtn').attr('disabled', true).text('库存为空');
            } else {
                $('#killBtn').attr('disabled', false);
            }
        });
    },
    // 倒计时
    countdown: function (seckillId, nowTime, startTime, endTime) {
        // 时间判断
        var seckillBox = $('#seckillBox');
        if (nowTime > endTime) {
            // 秒杀结束
            seckillBox.html('秒杀结束!');
        } else if (nowTime < startTime) {
            // 秒杀未开始，计时事件绑定
            var killTime = new Date(startTime + 1000);
            seckillBox.countdown(killTime, function (event) {
                // 时间格式
                var format = event.strftime('秒杀倒计时：%D天 %H时 %M分 %S秒');
                seckillBox.html(format);
                // 时间完成后回调事件
            }).on('finish.countdown', function () {
                // 获取秒杀地址，控制显示逻辑，执行秒杀
                seckill.handleSeckill(seckillId, seckillBox);
            });
        } else {
            // 秒杀开始
            seckill.handleSeckill(seckillId, seckillBox);
        }
    },
    // 详情页秒杀逻辑
    detail: {
        // 详情页初始化
        init: function (params) {
            // 规划我们的交互流程
            var startTime = params['startTime'];
            var endTime = params['endTime'];
            var seckillId = params['seckillId'];
            // 计时交互
            var startTime = params['startTime'];
            var endTime = params['endTime'];
            var seckillId = params['seckillId'];
            $.get(seckill.URL.now(), {}, function (result) {
                if (result['resultCode'] == 200) {
                    var nowTime = result['data'];
                    // 时间判断，计时交互
                    seckill.countdown(seckillId, nowTime, startTime, endTime);
                } else {
                    console.log(result['msg']);
                }
            });
        }
    }
}
