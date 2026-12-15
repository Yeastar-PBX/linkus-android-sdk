# linkus-android-sdk

> Linkus Mobile 客户端将 Android 手机与 Yeastar P 系列 PBX 系统、Cloud PBX和S 系列 VoIP PBX集成在一起。它通过一致的办公室体验和强大的协作功能提高效率，离开办公室工作时绝不会错过任何一个电话，通过公司 PBX 拨打 VoIP 电话可降低移动语音费用。YLS-SDK基于Linkus近十年在VOIP领域的技术沉淀， 致力于帮助开发者轻松集成语音通话能力，满足语音通讯的需求。

## 1.前置条件

- 请先和星纵信息的商务达成合作协议

- 已经部署了Yeastar P系列的IPPBX

- 拥有自己的Android应用（原生开发）

- 准备如下开发环境：
  
  ```
  Android Studio Arctic Fox 及以上
  Java 11
  Gradle 6.5
  Android Gradle Plugin 4.1.1
  Android v5.0 及以上版本
  ```

## 2. 接入流程

### 2.1 导入SDK

#### 2.1.1 手动导入aar包

直接导入"linkus-sdk.aar"

#### 2.1.2 通过maven导入

#### 2.1.3 混淆配置

> aar包中已包含混淆文件，无需特殊配置

### 2.2 初始化

```java
    /**
     * SDK初始化
     *
     * @param context 上下文
     * @param config 配置信息
     */
    public ResultVo initYlsSDK(Context context, YlsInitConfig config)
```

#### 2.2.1 一键初始化

> 一键初始化，默认的SDK信息保存地址是{应用沙盒内的file}/yls_sdk
> 
> 注意：**初始化只能执行一次，必须在主进程中执行**

```java
YlsBaseManager.getInstance().initYlsSDK(this, null);
```

#### 2.2.2 初始化参数设置

> 除了使用默认参数，用户也能自己设置初始化参数，目前开放的有SDK信息保存地址、自动增益、降噪、回音消除、是否pad等

```java
YlsInitConfig config = new YlsInitConfig.Builder(projectPath)//SDK信息保存地址（包括SDK日志信息的地址）
        .supportCallWaiting(false)//是否支持CallWaiting，默认不支持
        .agc(true)//开启自动增益,默认开启
        .ec(true)//开启回音消除,默认开启
        .nc(true)//开启主动降噪,默认开启
        .setPad(true)//是否pad，不设置的时候由sdk自行判断，如果sdk的判断有误，可自行设置
        .key("")//数据库密码
        .codeC(codec)//sip编码
        .deviceName("Room-101-Tab1")//多端登录设备名（可选，建议≤64字节），不设置时缺省=系统设备名→BRAND MODEL，见2.3.5
        .build();
YlsBaseManager.getInstance().initYlsSDK(this, config);
```

#### 2.2.3 自动增益开关

```java
/**
 * agc音频自动增益
 *
 * @return
 */
public void agcSetting(Context context, boolean isOpen)
```

> 使用方法

```java
YlsBaseManager.getInstance().agcSetting(getContext(), true);
```

#### 2.2.4 回音消除开关

```java
/**
 * 回音消除
 *
 * @return
 */
public void echoSetting(Context context, boolean isOpen)
```

> 使用方法

```java
YlsBaseManager.getInstance().echoSetting(getContext(), true);
```

#### 2.2.5 主动降噪开关

```java
/**
 * 主动降噪
 *
 * @return
 */
public void ncSetting(Context context, boolean isOpen)
```

> 使用方法

```java
YlsBaseManager.getInstance().ncSetting(getContext(), true);
```

#### 2.2.6 设置SIP编码

```java
/**
* 设置编解码
* 注意：设置编解码后，新的编码格式只对新的通话生效，对已经建立的通话不生效
*/
public void setCodec(Context context, String codec)
```

> 使用方法

```java
YlsCallManager.getInstance().setCodec(getContext(), (String) newValue);
```

#### 2.2.7 设置是否呼叫等待

```java
/**
* 设置是否支持callWaiting
* @param supportCallWaiting
*/
public void setSupportCallWaiting(boolean supportCallWaiting)
```

> 使用方法
> 
> **注意：该方法必须在《2.3.4 sdk通知回调》中的重连成功通知onReconnectSuccess中调用才能成功**

```java
YlsCallManager.getInstance().setSupportCallWaiting(false);
```

### 2.3 登录

#### 2.3.1 首次登录

> 注意，localeIp,localePortI和remoteIp, remotePortI必须有一组是有值的

```java
/**
 * 手动登录
 *
 * @param context
 * @param userName
 * @param passWord
 * @param localeIp
 * @param localePort
 * @param remoteIp
 * @param remotePort
 * @param requestCallback 登录结果回调
 * @return
 */
public void loginBlock(Context context, String userName, String passWord, String localeIp, int localePort,
        String remoteIp, int remotePort, RequestCallback<Boolean> requestCallback)
```

> linkus sdk mobile端登录错误码：
> 1： 连接不上服务器
> -5： 连接服务器成功但是登录请求没有响应
> 403：用户名或密码错误
> 405：客户端被禁用
> 407：账号被锁定
> 416：请求ip被禁止（pbx开启国家防御）

> 使用方法

```java
YlsLoginManager.getInstance().loginBlock(this, userName, password, localeIp,localePortI, remoteIp, remotePortI, new RequestCallback() {
    @Override
    public void onSuccess(Object result) {
        closeProgressDialog();
        startActivity(new Intent(LoginActivity.this, DialPadActivity.class));
    }

    @Override
    public void onFailed(int code) {
        closeProgressDialog();
        String failStr = getString(R.string.login_tip_login_failed,code);
        Toast.makeText(LoginActivity.this, failStr, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onException(Throwable exception) {
        closeProgressDialog();
        Toast.makeText(LoginActivity.this, R.string.login_tip_login_exception, Toast.LENGTH_LONG).show();
    }
});
```

#### 2.3.2 缓存登录

```java
public void cacheLogin(int networkType) 
```

> 使用方法

```java
int networkType = NetWorkUtil.getNetWorkType(this);
YlsLoginManager.getInstance().cacheLogin(networkType);
```

#### 2.3.3 登录状态

```java
/**
 * 判断是否登录上
 * @return
 */
public boolean isLoginEd()
```

> 使用方法

```java
boolean isLoginEd = YlsLoginManager.getInstance().isLoginEd();
```

#### 2.3.4 连接状态

```java
/**
 * 与服务器的连接状态
 * @return
 */
public synchronized boolean isConnected() 
```

> 使用方法

```java
YlsLoginManager.getInstance().isConnected();
```

#### 2.3.4 sdk通知回调

> 注意：部分接口必须在重连成功后调用才能生效

```java
YlsBaseManager.getInstance().setSdkCallback(new SdkCallback() {
//cdr变更通知
@Override
public void onCdrChange(int syncResult) {}
//退出登录通知
@Override
public void onLogout(int type) {}
//退出登录通知（带提示文案，如1005多端被踢/超限/异地登录的区分提示，见2.3.5）
@Override
public void onLogout(int type, String message) {}
//重连成功通知
@Override
public void onReconnectSuccess() {}
//SIP注册状态变更通知
@Override
public void onRegisterStateChange(int registerStatus, int statusCode) {}
```

> 其中退出类型如下

```
SdkEventCode.EVENT_USER_RELOGIN://1005 帐号在其他地方登录或达到同时注册数上限（多端场景经onLogout(int,String)回调区分被踢/超限/异地登录文案）

SdkEventCode.P_EVENT_DISABLE_LINKUS_APP://20014 linkus被禁用了

SdkEventCode.EVENT_LOGIN_LOCKED://1009 账号被锁住

SdkEventCode.EVENT_LOGIN_INFO_ILLEGAL://1010 缓存登录信息错误

SdkEventCode.EVENT_CACHE_LOGIIN_USER_NOTFOUND://1011 缓存登录信息为空

SdkEventCode.P_EVENT_LOGIN_MODE_CHANGE://20008 登录模式变更

SdkEventCode.P_EVENT_COUNTRY_IP_LIMIT://20083 ip登录限制

SdkEventCode.P_EVENT_LICENSE_EXPIRE://20093 pbx未激活

SdkEventCode.P_EVENT_SDK_STATUS_CHANGE://20153 sdk状态变更

SdkEventCode.P_EVENT_SDK_ACCESSKEY_CHANGE://20154 sdk accesskey变更
```

#### 2.3.5 多端登录（同账号多设备同时在线）

> 支持 P 系列 PBX 23.1 及以上版本（登录返回的 `pApiVersion >= 31`）。同一分机账号可在多台设备上同时登录在线（如酒店客房多平板场景），同时在线数量上限由 PBX 侧配置（可联系技术支持调整，最高 20）。SDK 侧使用方式不变：初始化与登录流程照旧，多端适配自动生效。

> **自动行为（无需额外调用）**
> 1. 登录请求自动携带本机设备名（`YlsInitConfig.Builder#deviceName()` 指定，缺省=系统设备名→BRAND MODEL）
> 2. SIP 注册请求自动携带 `Device-Mark`（本机稳定标识）/ `Device-Remark`（设备名）自定义头，服务端据此区分多端设备
> 3. 登录成功与断线重连成功后，自动向服务端上报本机设备（静默执行，失败不重试、重连后自动再上报）
> 4. 被其他端踢出或超出同时注册数上限时，经 `onLogout(int, String)` 回调区分文案提示（见2.3.4）

```java
/**
 * 是否支持多端登录（判断条件：登录返回的 LoginResultVo.pApiVersion >= 31）
 */
public boolean isSupportMultiStation()

/**
 * 本机设备标识（稳定UUID，卸载重装不变；恢复出厂后会变化）
 */
public String getDeviceMark()

/**
 * 当前生效的设备名（initYlsSDK 时确定：配置口指定 → 系统设备名 → BRAND MODEL）
 */
public String getDeviceName()
```

> 使用方法

```java
if (YlsMultiStationManager.getInstance().isSupportMultiStation()) {
    String deviceMark = YlsMultiStationManager.getInstance().getDeviceMark();
    String deviceName = YlsMultiStationManager.getInstance().getDeviceName();
}
```

> 注意：
> - 多台设备同时在线时，建议各自的 `deviceName` 显式指定以便区分（如 "Room-101-Tab1"）
> - 同一账号混用不支持多端的旧版本 SDK 时，服务端可能将设备判为同一台导致互踢，多端场景请全部设备使用支持多端的 SDK 版本

### 2.4 通话相关操作

> **通话相关大部分在YlsCallManager**

#### 2.4.1 呼叫

```java
/**
 * 拨打电话
 *
 * @param callNumber
 * @param netWorkAvailable 网络是否可用
 * @return
 */
public void makeNewCall(String callNumber, boolean netWorkAvailable)
```

> 使用方法

```java
YlsCallManager.getInstance().makeNewCall(number, netWorkAvailable);
```

#### 2.4.2 接听来电

```java
YlsCallManager.getInstance().answerCall(callId);
```

#### 2.4.3 拒接

```java
YlsCallManager.getInstance().answerBusy(context, callId);
```

#### 2.4.4 通话结束挂断

```java
YlsCallManager.getInstance().hangUpCall(context, callId);
```

#### 2.4.5 hold通话

```java
YlsCallManager.getInstance().holdCall(inCallVo);
```

#### 2.4.6 解hold通话

```java
YlsCallManager.getInstance().unHoldCall(getContext(), inCallVo);
```

#### 2.4.7 咨询转

```java
YlsCallManager.getInstance().makeTransferCall(context, calleeName, number, trunkName, route, object);
```

#### 2.4.8 咨询转确定转移

```java
YlsCallManager.getInstance().confirmTransfer(App.getInstance().getContext());
```

#### 2.4.9 盲转

```java
YlsCallManager.getInstance().blindTransferCall(context, callOutNumber);
```

#### 2.4.10 静音/取消静音

```java
/**
 * 通话界面进行mute unMute操作
 */
public void mute(InCallVo inCallVo)
```

#### 2.4.11 录音

```java
/**
 * 录音
 *
 * @param vo
 * @return
 */
public int record(InCallVo vo)
```

#### 2.4.12 发送DTMF

```java
/**
 * dtmf
 *
 * @param callId
 * @return
 */
public int sendDtmf(int callId, String recordCode)
```

#### 2.4.13 显示通话质量

```java
CallQualityVo callQualityVo = YlsCallManager.getInstance().getCallQuality();
```

#### 2.4.14 通话状态回调

```java
YlsCallManager.getInstance().setCallStateCallback(new CallStateCallback() {
//通话回调
@Override
public void onCallStateChange(CallStateVo callStateVo) {
        EventBus.getDefault().post(new CallStateEvent(callStateVo));
        }

//通话质量等级回调
@Override
public void onNetWorkLevelChange(int callId, int networkLevel) {
        EventBus.getDefault().postSticky(new NetWorkLevelEvent(callId, networkLevel));
        }

//网络连接变化回调
@Override
public void onConnectChange() {
        EventBus.getDefault().postSticky(new ConnectionChangeEvent());
        }

//录音状态回调
@Override
public void onRecordChange(boolean isRecording) {
        EventBus.getDefault().post(new RecordEvent(isRecording));
        }

        });
```

#### 2.4.15 通话UI回调

```java
YlsCallManager.getInstance().setActionCallback(new ActionCallback() {
@Override
public void onFinishCall() {
        //结束通话回调
        finishAllCall(context);
        }

@Override
public void onNewCall() {
        //来电弹窗回调
        jump2CallActivity(context);
        }

@Override
public void onCallWaiting() {
        //call waiting回调
        EventBus.getDefault().post(new CallWaitingEvent());
        SoundManager.getInstance().startPlay(context, YlsConstant.SOUND_CALL_WAITING_TYPE);
        }

@Override
public void onMissCallClick() {
        //收到misscall的回调
        }

@Override
public void onStopMicroPhoneService() {
        //Android11以上通话在后台时需要开启前台服务，通话结束后停止前台服务的回调
        }

@Override
public void onDismissPopupView() {
        //音频路由弹窗消失的回调
        dismissPopupView();
        }

@Override
public void onNotifyAudioChange() {
        //音频路由变更的回调
        notifyAudioChange();
        }
        });
```

#### 2.4.15 DTMF回调

```java
YlsCallManager.getInstance().setDtmfCallback(dtmf -> {
    //dtmf 回调
    LogUtil.i("dtmf:" + dtmf);
});
```

### 2.5 推送

#### 2.5.1 推送设置

为了提高通话送达率，Linkus SDK引入手机系统厂商推送。手机系统级别的厂商推送（如小米、华为、vivo、OPPO、荣耀等）的优势在于其拥有稳定的系统级长连接，可以做到随时接收推送。您可以通过集成各手机厂商推送 SDK，与 Linkus SDK 搭配使用，实现离线推送功能。

> **注意：该方法必须在《2.3.4 sdk通知回调》中的重连成功通知onReconnectSuccess中调用才能成功**

```java
/**
 * 设置推送信息
 *
 * @param mode: huawei, xiaomi, honor, vivo, oppo, firebase
 * @param token
 * @param requestCallback
 * @return
 */
public void setPushInfo(String mode, String token, RequestCallback requestCallback)
//使用方法示例
YlsBaseManager.getInstance().setPushInfo("honor", clientid, new RequestCallback() {
@Override
public void onSuccess(Object result) {

        }

@Override
public void onFailed(int code) {

        }

@Override
public void onException(Throwable exception) {

        }
});
```

#### 2.5.2 推送处理

```java
String data = new String(payload);
JSONObject jsonObject = null;
try {
    jsonObject = new JSONObject(data);
} catch (JSONException e) {
    e.printStackTrace();
}
YlsCallManager.getInstance().handlerPushMessage(context, jsonObject);
```

#### 2.5.3 推送问题相关

##### 2.5.3.1 Firebase推送

##### 2.5.3.2 华为推送

需要申请高优先级通知权限：https://developer.huawei.com/consumer/cn/doc/HMSCore-Guides/faq-0000001050042183#section037425218509

##### 2.5.3.3 荣耀推送

需要申请VOIP权益：https://developer.honor.com/cn/docs/11002/guides/faq

##### 2.5.3.4 vivo推送

vivo推送需要申请权限：https://dev.vivo.com.cn/documentCenter/doc/c7facbddba34455aa7bd0dd99767801e#w1-73104266

##### 2.5.3.5 oppo推送

开通私信通道权限：https://open.oppomobile.com/new/developmentDoc/info?id=13216

##### 2.5.3.6 小米推送

私信消息权限申请：https://dev.mi.com/distribute/doc/details?pId=1655#_4

### 2.6 通话记录

#### 2.6.1 获取通话记录

> 获取最多N条通话记录
> 
> **注意：cdr相关接口都在YlsCallLogManager**

```java
/**
 * 获取cdr数据
 *
 * @return
 */
public List<CdrVo> getCdrList(int limit);
//调用示例
List<CdrVo> cdrVoList = YlsCallLogManager.getInstance().getCdrList(1000);
```

#### 2.6.2 删除通话记录

```java
/**
 * 删除cdr
 *
 * @param cdrIds 以","分隔的CdrVo的id字符串
 * @return
 */
public int deleteCdr(String cdrIds)
```

#### 2.6.3 删除所有通话记录

```java
/**
 * 删除所有cdr
 *
 * @return
 */
public int deleteAllCdr()
//调用示例
btnCdrClear.setOnClickListener(v -> YlsCallLogManager.getInstance().deleteAllCdr());
```

#### 2.6.4 标记所有未读为已读

```java
/**
 * 标记已读
 *
 * @return
 */
public void readAllCdr()
```

#### 2.6.5 未接来电数量

```java
/**
 * 未接来电cdr数量
 *
 * @return
 */
public int getMissCallCdrCount();
```

### 2.7 多方通话（至多五方）

> **注意：多方通话接口都在YlsCallManager里**

#### 2.7.1 添加多方通话

```java
/**
 * 多方通话呼出
 */
public void makeMultipartyCall(String number, String trunkName, String route, Activity activity, Object obj)
```

#### 2.7.2 挂断多方通话中的单通

```java
/**
 * 多方通话中挂断单通通话
 *
 * @return
 */
public void hangUpSingleCall(Context context, int callId)
```

#### 2.7.3 静音/取消静音多方通话中的单通

```java
/**
 * 多方通话中对单个成员进行mute unMute操作
 */
public void muteSingleMember(InCallVo inCallVo)
```

#### 2.7.4 多方通话其他接口

```java
/**
 * 多方通话中所有通话的callID数组
 */
public int[] getCallIdArrays()

/**
 * 多方通话中所有mute通话的callID数组
 */
public int[] getMuteArrays()

/**
 * 多方通话中所有hold通话的callID数组
 */
public int[] getHoldArrays()

/**
 * 是否在多方通话中
 *
 * @return
 */
public boolean isInMultipartyCall()

/**
 * 设置是否在多方通话中
 *
 * @param inMultipartyCall
 */
public void setInMultipartyCall(boolean inMultipartyCall)

/**
 * 多方通话是否hold所有人
 *
 * @return
 */
public boolean isInMultipartyHold()

/**
 * 获取多方通话hold开始时间
 *
 * @return
 */
public long getMultipartyHoldStartTime()

/**
 * 多方通话是否全体静音
 *
 * @return
 */
public boolean isMultipartyMute()

/**
 * 设置多方通话是否全体静音
 *
 * @param multipartyMute
 */
public void setMultipartyMute(boolean multipartyMute)

/**
 * 获取多方通话开始时间
 *
 * @return
 */
public long getMultipartyCallStartTime()

/**
 * 是否达到多方通话最大值(4通)
 *
 * @return
 */
public boolean reachMultiPartyCallsLimit()

/**
 * 判断多方通话是否在录音
 *
 * @return
 */
public boolean isMultipartyCallRecord(LinkedList<InCallVo> list)

/**
 * 判断多方通话的录音是否可用
 *
 * @return
 */
public boolean isMultiPartyCallRecordAble()

/**
 * 判断多方通话的录音是否禁用
 *
 * @return
 */
public boolean isMultiPartyCallAlwaysRecordDisable()
```

### 2.8 会议室

#### 2.8.1会议室功能初始化

> **会议室初始化最好在Application主进程进行**
> 
> **会议室相关方法都在YlsConferenceManager里**

```java
YlsConferenceManager.getInstance().setConferenceCallback(context, new ConferenceCallback() {
@Override
public void onConferenceException(ConferenceVo conferenceVo) {
        //异常会议室回调
        EventBus.getDefault().postSticky(new ConferenceExceptionEvent(conferenceVo));
        }

@Override
public void onConferenceStatusChange(String conferenceId, String number, int status) {
        //会议室成员状态回调
        EventBus.getDefault().post(new ConferenceStatusEvent(conferenceId, number, status));
        }
        });
```

#### 2.8.2 获取会议室记录列表

```java
conferenceModelList = YlsConferenceManager.getInstance().getConferenceList();
```

#### 2.8.3 开始会议室

> **会议室名称限制：**
> 
> **1.不能使用包含 :、!、$、(、)、/、#、;、,、[、]、"、=、<、>、&、\、'、```、^、%、@、{、}、|、空格**
> 
> **2.长度不能超过63**
> 
> **注意：该方法必须在《2.3.4 sdk通知回调》中的重连成功通知onReconnectSuccess中调用才能成功**

```java
    /**
 * 发起会议室
 *
 * @param context
 * @param conferenceName
 * @param memberArray
 * @param requestCallback
 */
public void startConference(Context context, String conferenceName, String[] memberArray, RequestCallback requestCallback)
```

> 使用方法

```java
YlsConferenceManager.getInstance().startConference(activity, conferenceVo.getName(), numberArray, new RequestCallback() {
            @Override
            public void onSuccess(Object result) {
                view.dismissProgressDialog();
                activity.finish();
                Intent intent = new Intent(activity, CallContainerActivity.class);
                intent.putExtra(Constant.EXTRA_CONFERENCE, conferenceVo);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(intent);
            }

            @Override
            public void onFailed(int code) {
                view.dismissProgressDialog();
                YlsConferenceManager.getInstance().setConferenceVo(null);
                switch (code) {
                    case YlsConstant.CONFERENCE_NAME_LENGTH_ERROR:
                        ToastUtil.showToast("会议室名称长度不能超过63个字节");
                        break;
                    case YlsConstant.CONFERENCE_NAME_REGEX_ERROR:
                        ToastUtil.showLongToast("会议室名称不能使用包含 :、!、$、(、)、/、#、;、,、[、]、\"、=、<、>、&、\\、'、```、^、%、@、{、}、|、空格");
                        break;
                    case YlsConstant.CONFERENCE_IN_USE_ERROR:
                        ToastUtil.showToast(R.string.conference_tip_meeting);
                        break;
                    case YlsConstant.SDK_NETWORK_DISABLE:
                    case YlsConstant.SDK_LOGIN_DISABLE:
                        ToastUtil.showToast(R.string.connectiontip_connect_fail);
                        break;

                    default:
                        break;
                }
            }

            @Override
            public void onException(Throwable exception) {
                view.dismissProgressDialog();
            }
        });
```

#### 2.8.4 返回异常会议室

> **注意：该方法必须在《2.3.4 sdk通知回调》中的重连成功通知onReconnectSuccess中调用才能成功**

```java
/**
 * 返回异常会议室
 *
 * @param conferenceId
 * @param member
 * @return
 */
public ResultVo returnConferenceBlock(String conferenceId, String member)
```

#### 2.8.5 会议进行中的接口

> **注意：该方法必须在《2.3.4 sdk通知回调》中的重连成功通知onReconnectSuccess中调用才能成功**

```java
/**
 * 会议室中
 * 会议室主持人
 * 静音/取消静音 所有成员
 *
 * @param conferenceId
 * @param member
 * @param isMute
 */
public ResultVo muteAllConferenceMemberBlock(String conferenceId, String member, boolean isMute)

/**
 * 会议室中
 * 会议室主持人
 * 静音/取消静音 单个会议室成员
 *
 * @param conferenceId
 * @param number
 * @param isMute
 */
public ResultVo muteConferenceMemberBlock(String conferenceId, String number, boolean isMute)

/**
 * 会议室中
 * 会议室主持人
 * 删除成员
 *
 * @param conferenceId
 * @param number
 */
public ResultVo kickConferenceMemberBlock(String conferenceId, String number)

/**
 * 会议室中
 * 邀请成员参加会议室
 *
 * @param conferenceId
 * @param number
 */
public ResultVo inviteConferenceMemberBlock(String conferenceId, String number)

/**
 * 会议室中
 * 重新邀请会议室成员(之前邀请了,但未进入的成员)
 *
 * @param conferenceId
 * @param number
 */
public ResultVo reInviteConferenceMemberBlock(String conferenceId, String number)

/**
 * 结束会议室
 *
 * @param context
 * @param callId
 * @param conferenceVo
 * @param callback
 * @return
 */
public void endConferenceBlock(Context context, int callId, ConferenceVo conferenceVo, RequestCallback callback)

/**
 * 返回异常会议室
 *
 * @param context
 * @param conferenceId
 * @param member
 * @return
 */
public ResultVo returnConferenceBlock(Context context, String conferenceId, String member)
```

#### 2.8.6 会议室其他接口

```java
    /**
 * 获取当前会议室缓存
 * @return
 */
public ConferenceVo getConferenceVo()

/**
 * 设置当前会议室缓存
 * @param conferenceVo
 */
public void setConferenceVo(ConferenceVo conferenceVo)

/**
 * 获取会议室倒计时的时间
 * 只有倒计时为负数时可以发起新的会议室
 *
 * @return
 */
public long getCountDownTime()

/**
 * 设置会议室结束时间
 *
 * @param endConferenceTime
 */
public void setEndConferenceTime(long endConferenceTime)

/**
 * 删除会议室记录
 *
 * @param conferenceId
 */
public void deleteConferenceLog(String conferenceId)

/**
 * 在小于9个成员前需要添加 [新增成员选项]
 *
 * @param memberList
 */
public void addNullMember(List<ConferenceMemberVo> memberList)

/**
 * 会议室主持人
 * 在小于9个成员的时候添加 [新增成员选项]
 * 在大于1个成员的时候添加 [删除成员选项]
 *
 * @param memberList 成员list
 */
public void addNullMemberByAdmin(List<ConferenceMemberVo> memberList)

/**
 * 删除 [新增成员选项]
 *
 * @param memberList
 */
public void removeNullMember(List<ConferenceMemberVo> memberList)

/**
 * 删除所有的会议室记录
 */
public void deleteAllConferenceLog()        
```

### 2.9 权限相关

> **通话相关的权限已经包括在aar的AndroidManifest.xml里了，我们遵循按需获取权限的原则申请危险权限**

```java
private void judgeCallPermission(Activity activity, String callee, String routePrefix, String name) {
        PermissionRequest request = new PermissionRequest(activity,
                new PermissionRequest.PermissionCallback() {
                    @Override
                    public void onSuccessful(List<String> permissions) {
                        jumpToInCallFragment(activity, callee, routePrefix, name);
                    }

                    @Override
                    public void onFailure(List<String> permissions) {
                        for (String str : permissions) {
                            LogUtil.w("onFailure:" + str);
                        }
                    }

                });
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            request.hasPermission(Manifest.permission.READ_PHONE_STATE, Manifest.permission.RECORD_AUDIO, Manifest.permission.BLUETOOTH_CONNECT);
        } else {
            request.hasPermission(Manifest.permission.READ_PHONE_STATE, Manifest.permission.RECORD_AUDIO);
        }

    }
```

### 2.10 常见问题

#### 2.10.1 初始化

```
-3000：yls-sdk的目录绝对地址为空

-3001：yls-sdk目录绝对地址的文件夹为空

YlsBaseManager.getInstance().initYlsSDK()出现上面两种返回码，需要检查一下sdk的文件地址是否正常。
```

#### 2.10.2 登录

《2.3.1 首次登录》查看回调接口

```java
public interface RequestCallback<T> {
    /**
     * 操作成功
     * @param result 操作结果
     */
     void onSuccess(T result);

    /**
     * 操作失败
     * @param code 错误码。
     *1： 连接不上服务器
     *-5： 连接服务器成功但是登录请求没有响应
     *403：用户名或密码错误
     *405：客户端被禁用
     *407：账号被锁定
     *416：请求ip被禁止（pbx开启国家防御）
     */
     void onFailed(int code);

    /**
     * 操作过程中发生异常
     * @param exception 异常详情
     */
     void onException(Throwable exception);
}
```

#### 2.10.3 通话

```
《2.4.14 通话状态回调》中
void onCallStateChange(CallStateVo callStateVo);
处理的是callStateVo.getStatusCode()的值

404/603：号码有误
486:您呼叫的用户正忙，请稍后再拨
408:用户无回应
480:您呼叫的用户暂时无人接听，请稍后再拨
410:号码变更
484:无效号码
488:呼叫不接受
403:禁止
400:错误请求
502:当前网络不可用，请检查网络设置
503:线路忙，请稍后再拨
其他：未知错误
```

#### 2.10.4 通话记录

```
《2.6.2 删除通话记录》、《2.6.3 删除所有通话记录》、《2.6.5 未接来电数量》返回值-1：分机已退出SDK登录
```

#### 2.10.5 会议室

```
-1000:网络不可用
-2000:sdk已退出登录
-5000:当前没有会议室
-6000:非法操作，非会议室主持人使用了主持人的操作（禁音其他人、踢出其他人）
-7000:发起会议，成员超过9个
-8000:发起会议，成员为空
```

### 2.11 其他事项

> 其他未尽事项可以结合demo来看

## 3. 更新日志
- 2026/12/15 更新sdk版本 1.2.16，新增多端登录功能（同账号多设备同时在线，P系列 pApiVersion>=31，见2.3.5）
  1. 初始化新增 deviceName 配置项，登录/SIP注册/设备上报自动携带设备身份（Device-Mark/Device-Remark）
  2. 新增 YlsMultiStationManager（多端能力查询 isSupportMultiStation / 设备标识 getDeviceMark / 设备名 getDeviceName）
  3. SdkCallback 新增 onLogout(int, String) 回调，1005 被踢/超限/异地登录提示区分
  4. 修复 LoginResultVo 序列化丢失 pApiVersion/supportVersion/supportMultiCall 字段的问题
- 2026/07/03 更新sdk版本 1.2.12
  1. 修复Android12网络切换监听不可靠问题
  2. demo项目增加对荣耀推送的支持
- 2026/06/30 更新sdk版本 1.2.11
  1. 增加对有线网络类型的支持
  
  2. 修复收到bye包却没有触发通话回调的问题
  
  3. 修复未注册成功时呼出静默失败问题，增加呼出重试机制
- 2025/12/05 更新sdk版本到1.2.9版本，增加支持有线网络的登录
- 2024/11/18 更新sdk版本到1.2.8版本，修复通话中音频切换问题，增加对dtmf回调的监听方法
- 2024/09/25 更新sdk版本到1.2.5版本，增加对Opus编码的兼容，补充readme文档
- 2024/02/05 增加对Pad的支持，开放编码、agc、ec、nc的单独设置接口
- 2023/09/22 新增通话UI回调说明
- 2023/09/19 新增权限申请说明
- 2023/08/11 新增退出的回调码【SdkEventCode.P_EVENT_SDK_STATUS_CHANGE://20153 sdk状态变更关闭sdk 或 sdk到期通知; SdkEventCode.P_EVENT_SDK_ACCESSKEY_CHANGE ：刷新access_key】 新增onReconnectSuccess()回调接口
- 2023/07/24 更新登录错误码
- 2023/07/10 提交1.0.9版本
  1. 新增多方通话功能
  2. 新增会议室功能
  3. SDK初始化接口变更，新增数据库加密秘钥设置
- 2023/06/28 提交1.0.8版本
- 2023/06/26 默认关闭callwaiting，新增cdr获取接口配置项，提交1.0.7版本