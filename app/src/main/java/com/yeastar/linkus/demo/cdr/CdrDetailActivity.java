package com.yeastar.linkus.demo.cdr;

import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import com.yeastar.linkus.demo.R;
import com.yeastar.linkus.demo.base.BaseActivity;
import com.yeastar.linkus.demo.call.CallManager;
import com.yeastar.linkus.service.cdr.vo.CdrOnlineVo;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 在线 CDR 详情页：字段展示 + 回拨（复用 demo 既有 CallManager.call 路径）。
 * vo 经 Intent 以 Serializable 传入（无本地库，不落 id 反查）。
 */
public class CdrDetailActivity extends BaseActivity {

    public static final String EXTRA_CDR = "extra_cdr";

    private TextView tvNumber;
    private TextView tvName;
    private TextView tvTime;
    private TextView tvDuration;
    private TextView tvStatus;
    private TextView tvType;
    private TextView tvPath;
    private TextView tvDod;
    private Button btnCall;
    private CdrOnlineVo vo;

    public CdrDetailActivity() {
        super(R.layout.activity_cdr_detail);
    }

    public static void start(Context context, CdrOnlineVo vo) {
        if (vo == null) {
            return;
        }
        Intent starter = new Intent(context, CdrDetailActivity.class);
        starter.putExtra(EXTRA_CDR, vo);
        context.startActivity(starter);
    }

    @Override
    public void beforeSetView() {
        setTitle(R.string.cdr_detail_title);
    }

    @Override
    public void findView() {
        vo = (CdrOnlineVo) getIntent().getSerializableExtra(EXTRA_CDR);
        tvNumber = findViewById(R.id.tv_cdr_detail_number);
        tvName = findViewById(R.id.tv_cdr_detail_name);
        tvTime = findViewById(R.id.tv_cdr_detail_time);
        tvDuration = findViewById(R.id.tv_cdr_detail_duration);
        tvStatus = findViewById(R.id.tv_cdr_detail_status);
        tvType = findViewById(R.id.tv_cdr_detail_type);
        tvPath = findViewById(R.id.tv_cdr_detail_path);
        tvDod = findViewById(R.id.tv_cdr_detail_dod);
        btnCall = findViewById(R.id.btn_cdr_detail_call);

        if (vo == null) {
            finish();
            return;
        }
        String number = TextUtils.isEmpty(vo.getNumber()) ? "" : vo.getNumber();
        tvNumber.setText(number);
        tvName.setText(TextUtils.isEmpty(vo.getContact_name()) ? "" : vo.getContact_name());
        tvTime.setText(getString(R.string.cdr_detail_time) + ": "
                + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date(vo.getTimestamp() * 1000)));
        tvDuration.setText(getString(R.string.cdr_detail_duration) + ": " + CdrOnlineAdapter.formatDuration(vo.getTalk_duration()));
        tvStatus.setText(getString(R.string.cdr_detail_status) + ": " + statusText(vo.getStatus()));
        tvType.setText(getString(R.string.cdr_detail_type) + ": "
                + (TextUtils.isEmpty(vo.getCall_type()) ? "-" : vo.getCall_type()));
        // 路由信息行（第八次调整 2026-12-16）：按 path_type 区分队列/响铃组/IVR，号码优先、名称附带
        tvPath.setText(pathText());
        tvDod.setText(getString(R.string.cdr_detail_dod) + ": "
                + (TextUtils.isEmpty(vo.getDod_number()) ? "-" : vo.getDod_number()));

        btnCall.setOnClickListener(v -> {
            if (TextUtils.isEmpty(number)) {
                Toast.makeText(getApplicationContext(), "号码不能为空!", Toast.LENGTH_LONG).show();
                return;
            }
            CallManager.getInstance().call(CdrDetailActivity.this, number,
                    TextUtils.isEmpty(vo.getContact_name()) ? number : vo.getContact_name());
            finish();
        });
    }

    private String statusText(int status) {
        switch (status) {
            case CdrOnlineVo.STATUS_OUTGOING:
                return getString(R.string.cdr_status_outgoing);
            case CdrOnlineVo.STATUS_MISSED:
                return getString(R.string.cdr_status_missed);
            case CdrOnlineVo.STATUS_INCOMING:
            default:
                return getString(R.string.cdr_status_incoming);
        }
    }

    /**
     * 路由信息行：按 path_type 区分队列/响铃组/IVR（标准版仅二分 RingGroup/Queue，IVR 为本需求补充；
     * 其他非空类型原样展示兜底），号码优先、名称附带；无路由信息展示 "-"
     */
    private String pathText() {
        if (TextUtils.isEmpty(vo.getPath_type())) {
            return "-";
        }
        String pathType = vo.getPath_type().trim();
        Integer labelRes = null;
        if ("Queue".equalsIgnoreCase(pathType)) {
            labelRes = R.string.cdr_path_queue;
        } else if ("RingGroup".equalsIgnoreCase(pathType)) {
            labelRes = R.string.cdr_path_ring_group;
        } else if ("IVR".equalsIgnoreCase(pathType)) {
            labelRes = R.string.cdr_path_ivr;
        }
        if (labelRes == null) {
            // 未知路由类型：原样展示服务端值
            return pathType;
        }
        String number = TextUtils.isEmpty(vo.getPath_number()) ? "" : vo.getPath_number().trim();
        String name = TextUtils.isEmpty(vo.getPath_name()) ? "" : vo.getPath_name().trim();
        String value;
        if (!TextUtils.isEmpty(number)) {
            value = TextUtils.isEmpty(name) ? number : name + " (" + number + ")";
        } else {
            value = TextUtils.isEmpty(name) ? "-" : name;
        }
        return getString(labelRes) + ": " + value;
    }
}
