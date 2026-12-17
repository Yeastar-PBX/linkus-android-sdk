package com.yeastar.linkus.demo;

import static com.yeastar.linkus.demo.utils.ToastUtil.showToast;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.constraintlayout.motion.widget.MotionLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.yeastar.linkus.constant.SdkEventCode;
import com.yeastar.linkus.demo.call.CallContainerActivity;
import com.yeastar.linkus.demo.call.CallManager;
import com.yeastar.linkus.demo.cdr.CdrDetailActivity;
import com.yeastar.linkus.demo.cdr.CdrOnlineAdapter;
import com.yeastar.linkus.demo.conference.ConferenceListActivity;
import com.yeastar.linkus.demo.eventbus.CallLogChangeEvent;
import com.yeastar.linkus.demo.eventbus.CdrOnlineChangeEvent;
import com.yeastar.linkus.demo.eventbus.ClearNumberEvent;
import com.yeastar.linkus.demo.eventbus.ConferenceExceptionEvent;
import com.yeastar.linkus.demo.eventbus.ToggleDialPadEvent;
import com.yeastar.linkus.demo.utils.permission.PermissionRequest;
import com.yeastar.linkus.demo.widget.ActionSheetDialog;
import com.yeastar.linkus.demo.widget.ClickImageView;
import com.yeastar.linkus.demo.widget.CrossFadeImageView;
import com.yeastar.linkus.demo.widget.CustomProgressDialog;
import com.yeastar.linkus.demo.widget.Dialpad.DialPadLayout;
import com.yeastar.linkus.demo.widget.VerticalRecyclerView;
import com.yeastar.linkus.service.base.ConnectionUtils;
import com.yeastar.linkus.service.base.vo.ResultVo;
import com.yeastar.linkus.service.call.vo.CdrVo;
import com.yeastar.linkus.service.callback.RequestCallback;
import com.yeastar.linkus.service.cdr.YlsCallLogManager;
import com.yeastar.linkus.service.cdr.YlsCdrOnlineManager;
import com.yeastar.linkus.service.cdr.vo.CdrOnlineVo;
import com.yeastar.linkus.service.cdr.vo.CdrSearchResultVo;
import com.yeastar.linkus.service.cdr.vo.UnReadCdrVo;
import com.yeastar.linkus.service.conference.YlsConferenceManager;
import com.yeastar.linkus.service.conference.vo.ConferenceVo;
import com.yeastar.linkus.service.log.LogUtil;
import com.yeastar.linkus.service.login.YlsLoginManager;
import com.yeastar.linkus.utils.BetterAsyncTask;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.util.ArrayList;
import java.util.List;

public class DialPadActivity extends AppCompatActivity {

    private CrossFadeImageView callIv;
    private MotionLayout mMotionLayout;
    private ClickImageView mDialPadFold;
    private VerticalRecyclerView rv;
    private String number;
    private boolean dialPadShown = true;
    private DialPadLayout mDialPadLayout;
    private CdrAdapter adapter;
    // 在线 CDR 首页直显（门禁满足时启用，第三轮澄清 2026-12-16）
    private boolean onlineCdrMode;
    private CdrOnlineAdapter onlineAdapter;
    private int onlineNextPage = 1;
    private boolean onlineEnd;
    private boolean onlineLoading;
    // 在途请求期间又有首页刷新请求（类型切换/WS 事件/60001 重试）：挂起，待在途回调结束后补拉
    private boolean onlinePendingFirstPage;
    private final Handler onlineDebounce = new Handler(Looper.getMainLooper());
    private final Runnable onlineRefresh = this::loadOnlineFirstPage;
    // 话单类型下拉（第四轮澄清 2026-12-16：支持队列时可选「全部」=个人+队列归并等类型）
    private Spinner cdrTypeSpinner;
    private final List<Integer> cdrTypes = new ArrayList<>();
    private int currentCdrType;
    // 队列项是否已出现过：首次探知支持队列（未读响应回来）时自动「个人全部」→「全部」，仅此一次，之后尊重用户手选
    private boolean queueVisShown;
    private CustomProgressDialog progressDialog;
    private TextView tvTip;
    private static BetterAsyncTask<Void, Void, Integer> conferenceExceptionTask;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dial_pad);
        App.getInstance().setMain(true);
        // 先判定模式再刷未读数：在线模式走服务端查询（并首次发现队列可见性），否则会误走本地库分支
        onlineCdrMode = YlsCdrOnlineManager.getInstance().isSupportOnlineCdr();
        updateCdr();
        mDialPadLayout = findViewById(R.id.dial_pad_layout);
        mMotionLayout = findViewById(R.id.motionLayout);
        mDialPadFold = findViewById(R.id.dial_pad_fold);
        callIv = findViewById(R.id.tab_dial_call_iv);
        tvTip = findViewById(R.id.tv_tip);
        rv = findViewById(R.id.rv);
        if (onlineCdrMode) {
            // 门禁满足：首页内嵌列表直接展示在线 CDR，顶部提供类型下拉
            onlineAdapter = new CdrOnlineAdapter();
            rv.setAdapter(onlineAdapter);
            cdrTypeSpinner = findViewById(R.id.spinner_cdr_type);
            cdrTypeSpinner.setVisibility(View.VISIBLE);
            currentCdrType = YlsCdrOnlineManager.getInstance().getDefaultCdrType();
            setupCdrTypeSpinner();
        } else {
            adapter = new CdrAdapter();
            rv.setAdapter(adapter);
        }
        setListener();
    }


    @Subscribe(threadMode = ThreadMode.MAIN, sticky = true)
    public void handlerClearNumber(ClearNumberEvent clearNumberEvent) {
        EventBus.getDefault().removeStickyEvent(clearNumberEvent);
        if (mDialPadLayout != null) {
            mDialPadLayout.setInputNumber("");
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void handlerToggleDialPad(ToggleDialPadEvent toggleDialPadEvent) {
        toggleDialPad(false);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void handleCallLogChange(CallLogChangeEvent callLogChangeEvent) {
        int fetchCdrResult = callLogChangeEvent.getResult();
        LogUtil.i("CallLogChangeEvent result=%d", fetchCdrResult);
        if (!onlineCdrMode) {
            // 在线模式下离线同步事件不刷首页列表（未读数仍刷新）
            initCdr();
        }
        updateCdr();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onCdrOnlineChange(CdrOnlineChangeEvent event) {
        if (!onlineCdrMode) {
            return;
        }
        // WS 事件防抖：连发只触发一次重拉
        onlineDebounce.removeCallbacks(onlineRefresh);
        onlineDebounce.postDelayed(onlineRefresh, 500);
        int code = event.getEventCode();
        if (code == SdkEventCode.P_EVENT_MISSCALL_CDR_CHANGE
                || code == SdkEventCode.P_EVENT_QUEUE_PROCESS_MISSCALL
                || code == SdkEventCode.P_EVENT_QUEUE_CALL_PERMISSION) {
            // 未接/队列相关变化：顺刷未读数；20157 权限变化还可能改变下拉可选项
            updateCdr();
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN, sticky = true)
    public void handleConferenceException(ConferenceExceptionEvent conferenceExceptionEvent) {
        if (conferenceExceptionEvent.getConferenceVo() != null) {
            tvTip.setVisibility(View.VISIBLE);
        } else {
            tvTip.setVisibility(View.GONE);
            EventBus.getDefault().removeStickyEvent(conferenceExceptionEvent);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    public void setListener() {
        mDialPadLayout.setDialPadCallBack(str -> {
            number = str;
        });
        if (onlineCdrMode) {
            onlineAdapter.setOnItemClickListener((adapter, view, position) -> {
                List<CdrOnlineVo> list = (List<CdrOnlineVo>) adapter.getData();
                CdrDetailActivity.start(DialPadActivity.this, list.get(position));
            });
            onlineAdapter.setOnItemLongClickListener((adapter, view, position) -> {
                List<CdrOnlineVo> list = (List<CdrOnlineVo>) adapter.getData();
                deleteOnlineCdr(list.get(position));
                return false;
            });
            rv.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override
                public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                    if (newState != RecyclerView.SCROLL_STATE_IDLE || onlineEnd || onlineLoading) {
                        return;
                    }
                    RecyclerView.LayoutManager lm = recyclerView.getLayoutManager();
                    if (lm instanceof LinearLayoutManager
                            && ((LinearLayoutManager) lm).findLastVisibleItemPosition() >= onlineAdapter.getItemCount() - 3) {
                        loadOnlineCdr(onlineNextPage);
                    }
                }
            });
        } else {
            adapter.setOnItemClickListener((adapter, view, position) -> {
                List<CdrVo> list = (List<CdrVo>) adapter.getData();
                CdrVo cdrVo = list.get(position);
                boolean isCallOut = cdrVo.getStatus().equals(CdrVo.CALL_STATUS_CALLOUT);
                String number = isCallOut ? cdrVo.getCallee() : cdrVo.getCaller();
                CallManager.getInstance().call(DialPadActivity.this, number, number + "");
            });
            adapter.setOnItemLongClickListener((adapter, view, position) -> {
                ActionSheetDialog actionSheetDialog = new ActionSheetDialog(DialPadActivity.this)
                        .builder()
                        .setCancelable(true)
                        .setCanceledOnTouchOutside(true)
                        .addSheetItem(R.string.public_delete,
                                ActionSheetDialog.SheetItemColor.Black, which -> {
                                    List<CdrVo> list = (List<CdrVo>) adapter.getData();
                                    CdrVo cdrVo = list.get(position);
                                    YlsCallLogManager.getInstance().deleteCdr(cdrVo.getId() + "");
                                });
                if (actionSheetDialog.getSheetItemCount() > 0) {
                    actionSheetDialog.show();
                }
                return false;
            });
        }
        callIv.setOnClickListener(v -> {
            if (callIv.getAltSrcAlpha() == 1) {
                toggleDialPad(true);
                return;
            }
            Editable text = mDialPadLayout.getTabDialInputTv().getText();
            if (text != null && TextUtils.isEmpty(text.toString().trim())) {
                Toast.makeText(getApplicationContext(), "号码不能为空!", Toast.LENGTH_LONG).show();
                return;
            }
            CallManager.getInstance().call(DialPadActivity.this, number, number + "");
        });
        mDialPadFold.setOnClickListener(v -> {
            toggleDialPad(false);
        });
        tvTip.setOnClickListener(v -> {
            requestConferencePermission(DialPadActivity.this);
        });
    }

    private void updateCdr() {
        if (onlineCdrMode) {
            YlsCdrOnlineManager.getInstance().getUnreadMissCallCount(
                    new RequestCallback<UnReadCdrVo>() {
                        @Override
                        public void onSuccess(UnReadCdrVo result) {
                            setTitle("未接来电数量:" + result.getTotalUnreadCount());
                            // 未读响应携带队列可见性/权限范围，可选项可能变化（如 20157 权限推送后）
                            setupCdrTypeSpinner();
                        }

                        @Override
                        public void onFailed(int code) {
                        }

                        @Override
                        public void onException(Throwable exception) {
                        }
                    });
            return;
        }
        int missCallCount = YlsCallLogManager.getInstance().getMissCallCdrCount();
        setTitle("未接来电数量:" + missCallCount);
    }

    private void toggleDialPad(boolean dialPadShown) {
        if (this.dialPadShown == dialPadShown) {
            return;
        }
        this.dialPadShown = dialPadShown;
        if (dialPadShown) {
            mMotionLayout.transitionToStart();
        } else {
            mMotionLayout.transitionToEnd();
        }
    }

    public String getNumber() {
        return number;
    }

    @Override
    public void onPause() {
        super.onPause();
        EventBus.getDefault().unregister(this);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!EventBus.getDefault().isRegistered(this)) {
            EventBus.getDefault().register(this);
        }
        initCdr();
    }

    private void initCdr() {
        if (onlineCdrMode) {
            loadOnlineFirstPage();
            return;
        }
        List<CdrVo> cdrVoList = YlsCallLogManager.getInstance().getCdrList(1000);
        adapter.setList(cdrVoList);
        adapter.notifyDataSetChanged();
    }

    private void loadOnlineFirstPage() {
        onlineEnd = false;
        if (onlineLoading) {
            // 在途请求未完成：挂起补拉，防类型切换/事件刷新被静默吞掉
            onlinePendingFirstPage = true;
            return;
        }
        loadOnlineCdr(1);
    }

    /** 在途回调结束后消费挂起的首页刷新请求 */
    private void runPendingOnlineRefresh() {
        if (onlinePendingFirstPage) {
            onlinePendingFirstPage = false;
            loadOnlineFirstPage();
        }
    }

    /**
     * 装配/刷新类型下拉：可选项来自 {@link YlsCdrOnlineManager#getCdrTypes()}（队列项按 PBX 权限动态出现）。
     * 选项集合无变化时不重建；当前类型被移除时回落默认类型并重拉。
     */
    private void setupCdrTypeSpinner() {
        if (!onlineCdrMode || cdrTypeSpinner == null) {
            return;
        }
        List<Integer> types = YlsCdrOnlineManager.getInstance().getCdrTypes();
        if (types.equals(cdrTypes)) {
            return;
        }
        boolean showQueue = YlsCdrOnlineManager.getInstance().isShowCdrQueue();
        // 首次探知支持队列（首进时可见性未知、未读响应回来后选项集合出现队列项）：自动升级默认类型
        boolean firstQueueShow = showQueue && !queueVisShown && !cdrTypes.isEmpty();
        queueVisShown = showQueue;
        cdrTypes.clear();
        cdrTypes.addAll(types);
        if (!cdrTypes.contains(currentCdrType)) {
            // 队列可见性变化导致当前类型不可用：回落默认类型并重拉
            switchCdrType(YlsCdrOnlineManager.getInstance().getDefaultCdrType(), true);
        } else if (firstQueueShow && currentCdrType == YlsCdrOnlineManager.CDR_TYPE_PERSONAL_ALL) {
            // 修复（2026-12-16）：首进加载的是「个人全部」（当时队列可见性未知），探知支持队列后自动切默认「全部」，
            // 免去手动再选一次；用户若已自选其他类型则不打扰
            switchCdrType(YlsCdrOnlineManager.getInstance().getDefaultCdrType(), true);
        }
        List<String> labels = new ArrayList<>(cdrTypes.size());
        for (Integer type : cdrTypes) {
            labels.add(cdrTypeLabel(type));
        }
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(this,
                R.layout.item_cdr_type_selected, labels);
        spinnerAdapter.setDropDownViewResource(R.layout.item_cdr_type_dropdown);
        cdrTypeSpinner.setAdapter(spinnerAdapter);
        cdrTypeSpinner.setSelection(cdrTypes.indexOf(currentCdrType), false);
        // 初始回调（position==当前类型）在 switchCdrType 内被幂等拦截，不会重复加载
        cdrTypeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < cdrTypes.size()) {
                    switchCdrType(cdrTypes.get(position), false);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void switchCdrType(int type, boolean forceReload) {
        if (type == currentCdrType && !forceReload) {
            return;
        }
        currentCdrType = type;
        // 类型切换：清缓存使在途回包作废（含 ALL 归并暂存区）
        YlsCdrOnlineManager.getInstance().clearCache();
        onlineNextPage = 1;
        loadOnlineFirstPage();
    }

    private String cdrTypeLabel(int type) {
        switch (type) {
            case YlsCdrOnlineManager.CDR_TYPE_ALL:
                return getString(R.string.cdr_type_all);
            case YlsCdrOnlineManager.CDR_TYPE_PERSONAL_ALL:
                return getString(R.string.cdr_type_personal);
            case YlsCdrOnlineManager.CDR_TYPE_PERSONAL_MISS:
                return getString(R.string.cdr_type_personal_miss);
            case YlsCdrOnlineManager.CDR_TYPE_QUEUE_ALL:
                return getString(R.string.cdr_type_queue);
            case YlsCdrOnlineManager.CDR_TYPE_QUEUE_MISS:
                return getString(R.string.cdr_type_queue_miss);
            case YlsCdrOnlineManager.CDR_TYPE_QUEUE_INCOMING:
                return getString(R.string.cdr_type_queue_incoming);
            default:
                return "";
        }
    }

    private void loadOnlineCdr(int page) {
        if (onlineLoading || onlineEnd || page < 1) {
            return;
        }
        onlineLoading = true;
        // 捕获发起时类型：期间发生类型切换则旧回包一律作废，防旧类型数据错挂到新类型（翻页混单）
        final int requestType = currentCdrType;
        YlsCdrOnlineManager.getInstance().getCdrList(requestType, page,
                new RequestCallback<CdrSearchResultVo>() {
                    @Override
                    public void onSuccess(CdrSearchResultVo result) {
                        onlineLoading = false;
                        if (requestType == currentCdrType) {
                            onlineEnd = result.isEnd();
                            onlineNextPage = result.isEnd() ? -1 : page + 1;
                            if (page == 1) {
                                onlineAdapter.setList(result.getCdrOnlineVoList());
                            } else {
                                onlineAdapter.addData(result.getCdrOnlineVoList());
                            }
                        }
                        runPendingOnlineRefresh();
                    }

                    @Override
                    public void onFailed(int code) {
                        onlineLoading = false;
                        LogUtil.w("DialPad online cdr load failed type=%d page=%d code=%d", requestType, page, code);
                        if (requestType == currentCdrType) {
                            if (code == YlsCdrOnlineManager.CODE_CDR_DELETED_BY_OTHER) {
                                // 话单被他端删除：整页重拉（走挂起补拉统一消费）
                                onlinePendingFirstPage = true;
                            } else if (page == 1) {
                                showToast(getString(R.string.cdr_load_failed));
                            }
                        }
                        runPendingOnlineRefresh();
                    }

                    @Override
                    public void onException(Throwable exception) {
                        onlineLoading = false;
                        runPendingOnlineRefresh();
                    }
                });
    }

    private void deleteOnlineCdr(CdrOnlineVo vo) {
        if (vo == null) {
            return;
        }
        // 个人话单可删；队列话单需 can_del==1（对齐标准版 canDelete）
        if (!vo.canDelete()) {
            showToast(getString(R.string.cdr_delete_forbidden));
            return;
        }
        // 长按弹确认框（第六次调整后首页为唯一删除入口，防误触）
        new AlertDialog.Builder(DialPadActivity.this)
                .setTitle(R.string.public_delete)
                .setMessage(R.string.cdr_delete_confirm)
                .setPositiveButton(R.string.public_delete, (dialog, which) ->
                        YlsCdrOnlineManager.getInstance().deletePersonalCdr(vo, new RequestCallback<Void>() {
                            @Override
                            public void onSuccess(Void result) {
                                onlineAdapter.remove(vo);
                            }

                            @Override
                            public void onFailed(int code) {
                                if (code == YlsCdrOnlineManager.CODE_CDR_DELETED_BY_OTHER) {
                                    loadOnlineFirstPage();
                                } else {
                                    showToast(getString(R.string.cdr_operate_failed));
                                }
                            }

                            @Override
                            public void onException(Throwable exception) {
                            }
                        }))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /**
     * 清空全部个人在线话单（在线模式菜单；deleteallpersonal 仅个人话单，队列话单保留）
     */
    private void confirmClearOnlineCdr() {
        new AlertDialog.Builder(DialPadActivity.this)
                .setTitle(R.string.public_delete)
                .setMessage(R.string.cdr_delete_all_confirm)
                .setPositiveButton(R.string.public_delete, (dialog, which) ->
                        YlsCdrOnlineManager.getInstance().deleteAllPersonalCdr(new RequestCallback<Void>() {
                            @Override
                            public void onSuccess(Void result) {
                                loadOnlineFirstPage();
                                updateCdr();
                            }

                            @Override
                            public void onFailed(int code) {
                                showToast(getString(R.string.cdr_operate_failed));
                            }

                            @Override
                            public void onException(Throwable exception) {
                            }
                        }))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /**
     * 未接话单全部标记已读（在线模式菜单，mark_type=personal），成功后刷新未读数与列表红点
     */
    private void markOnlineAllRead() {
        YlsCdrOnlineManager.getInstance().markPersonalMissCallRead(new RequestCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                updateCdr();
                loadOnlineFirstPage();
            }

            @Override
            public void onFailed(int code) {
                showToast(getString(R.string.cdr_operate_failed));
            }

            @Override
            public void onException(Throwable exception) {
            }
        });
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        App.getInstance().setMain(false);
        onlineDebounce.removeCallbacks(onlineRefresh);
        if (mDialPadLayout != null) {
            mDialPadLayout.mediaPlayRelease();
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.my_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case R.id.menu_logout:
                // 处理退出登录菜单项的点击事件
                showLargeProgressDialog();
                YlsLoginManager.getInstance().logout(this, new RequestCallback() {
                    @Override
                    public void onSuccess(Object result) {
                        finish();
                        startActivity(new Intent(DialPadActivity.this, LoginActivity.class));
                        closeProgressDialog();
                    }

                    @Override
                    public void onFailed(int code) {
                        closeProgressDialog();
                    }

                    @Override
                    public void onException(Throwable exception) {
                    }
                });

                return true;
            case R.id.menu_clear_cdr:
                // 处理清除所有cdr的点击事件：在线模式走服务端（仅个人话单），离线模式走本地库
                if (onlineCdrMode) {
                    confirmClearOnlineCdr();
                } else {
                    YlsCallLogManager.getInstance().deleteAllCdr();
                }
                return true;
            case R.id.menu_read_all:
                // 处理标记所有cdr已读的点击事件：在线模式走服务端，离线模式走本地库
                if (onlineCdrMode) {
                    markOnlineAllRead();
                } else {
                    YlsCallLogManager.getInstance().readAllCdr();
                }
                return true;
            case R.id.menu_conference:
                ConferenceListActivity.start(DialPadActivity.this);
                return true;
            case R.id.menu_setting:
                // 设置页面
                SettingsActivity.start(DialPadActivity.this);
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }

    private void showLargeProgressDialog() {
        showProgressDialog(R.string.setting_logging_out);
    }

    private void showProgressDialog(int tipRes) {
        if (progressDialog == null) {
            progressDialog = new CustomProgressDialog(this, CustomProgressDialog.TYPE_TEXT_MULTIPLE, tipRes, true);
        }
        if (!isDestroyed() && !isFinishing()) {
            progressDialog.show();
        }
    }

    private void closeProgressDialog() {
        if (isDestroyed() || isFinishing()) {
            return;
        }
        if (progressDialog != null) {
            progressDialog.dismiss();
            progressDialog = null;
        }
    }

    /**
     * 返回异常会议室先请求权限
     */
    private void requestConferencePermission(Activity activity) {
        PermissionRequest request = new PermissionRequest(activity, new PermissionRequest.PermissionCallback() {
            @Override
            public void onSuccessful(List<String> permissions) {
                returnExceptionConference(activity);
            }

            @Override
            public void onFailure(List<String> permissions) {
            }

        });
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            request.hasPermission(android.Manifest.permission.READ_PHONE_STATE, android.Manifest.permission.RECORD_AUDIO, android.Manifest.permission.BLUETOOTH_CONNECT);
        } else {
            request.hasPermission(android.Manifest.permission.READ_PHONE_STATE, Manifest.permission.RECORD_AUDIO);
        }
    }

    private void returnExceptionConference(Activity activity) {
        //判断网络是否可用，服务器是否连上
        if (YlsLoginManager.getInstance().isConnected() && ConnectionUtils.isRegister()) {
            showProgressDialog(R.string.conference_tip_get_information);
            ConferenceExceptionEvent conferenceExceptionEvent = EventBus.getDefault().getStickyEvent(ConferenceExceptionEvent.class);
            if (conferenceExceptionEvent != null && conferenceExceptionEvent.getConferenceVo() != null) {
                ConferenceVo conferenceVo = conferenceExceptionEvent.getConferenceVo();
                YlsConferenceManager.getInstance().setConferenceVo(conferenceVo);
                conferenceExceptionTask = new BetterAsyncTask<Void, Void, Integer>() {
                    @Override
                    public Integer doInBackground(Void... params) {
                        if (!TextUtils.isEmpty(YlsLoginManager.getInstance().getMyExtension())) {
                            ResultVo resultVo = YlsConferenceManager.getInstance().returnConferenceBlock(conferenceVo.getConferenceId(), YlsLoginManager.getInstance().getMyExtension());
                            return resultVo.getCode();
                        } else {
                            return 1;
                        }
                    }

                    @Override
                    public void onPostExecute(Integer returnFlag) {
                        //0.成功 1.失败 2.超时 3.服务器异常 4.会议结束
                        if (returnFlag == 0) {
                            returnException(activity, conferenceVo);

                        } else if (returnFlag == 4) {
                            showToast(R.string.conference_tip_end);
                            YlsConferenceManager.getInstance().setConferenceVo(null);
                        } else {
                            YlsConferenceManager.getInstance().setConferenceVo(null);
                            showToast(R.string.nonetworktip_error);
                        }
                        EventBus.getDefault().removeStickyEvent(ConferenceExceptionEvent.class);
                        tvTip.setVisibility(View.GONE);
                        closeProgressDialog();
                    }
                };
                conferenceExceptionTask.executeParallel();
            } else {
                closeProgressDialog();
            }
        }
    }

    private void returnException(Context context, ConferenceVo conferenceVo) {
        LogUtil.w("返回异常会议室");
        Intent intent = new Intent(context, CallContainerActivity.class);
        intent.putExtra(Constant.EXTRA_CONFERENCE, conferenceVo);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
        //已经有microphone前台服务不用重新启动
        if (CallManager.getInstance().getMicroPhoneServiceIntent() == null) {
            CallManager.getInstance().makeMicroPhoneNotification(context);
        }
    }

}