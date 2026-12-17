package com.yeastar.linkus.demo.cdr;

import android.text.TextUtils;

import androidx.annotation.NonNull;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.chad.library.adapter.base.viewholder.BaseViewHolder;
import com.yeastar.linkus.demo.R;
import com.yeastar.linkus.service.cdr.vo.CdrOnlineVo;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 在线 CDR 列表项：status 1 已接来电 / 2 未接 / 3 去电；未读红点由 20067 语义与本地缓存推导
 * （服务端无独立未读字段，Missed 过滤下未读态与 unread 数联动由列表页维护）
 */
public class CdrOnlineAdapter extends BaseQuickAdapter<CdrOnlineVo, BaseViewHolder> {

    public CdrOnlineAdapter() {
        super(R.layout.item_cdr_online);
    }

    @Override
    protected void convert(@NonNull BaseViewHolder holder, CdrOnlineVo vo) {
        String displayName = TextUtils.isEmpty(vo.getContact_name()) ? vo.getNumber() : vo.getContact_name();
        holder.setText(R.id.tv_cdr_name, displayName);
        holder.setText(R.id.tv_cdr_time,
                new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date(vo.getTimestamp() * 1000)));
        // 列表项不展示状态文字（第五轮澄清 2026-12-16），仅保留方向图标
        holder.setText(R.id.tv_cdr_duration, formatDuration(vo.getTalk_duration()));
        holder.setVisible(R.id.view_cdr_unread_dot, isUnread(vo));
        // 队列话单标签（「全部」归并视图下区分个人/队列来源）
        if (vo.isQueue()) {
            holder.setVisible(R.id.tv_cdr_queue, true);
            holder.setText(R.id.tv_cdr_queue, TextUtils.isEmpty(vo.getPath_name())
                    ? getContext().getString(R.string.cdr_type_queue) : vo.getPath_name());
        } else {
            holder.setVisible(R.id.tv_cdr_queue, false);
        }
        switch (vo.getStatus()) {
            case CdrOnlineVo.STATUS_OUTGOING:
                holder.setImageResource(R.id.iv_cdr_status, R.mipmap.ic_callout_cdr);
                break;
            case CdrOnlineVo.STATUS_INCOMING:
            case CdrOnlineVo.STATUS_MISSED:
            default:
                holder.setImageResource(R.id.iv_cdr_status, R.mipmap.ic_callin);
                break;
        }
    }

    /** 未读判定：未接 + 新话单（flag=new 为新一代未读标记，对齐标准版新话单语义） */
    private boolean isUnread(CdrOnlineVo vo) {
        return vo.getStatus() == CdrOnlineVo.STATUS_MISSED && vo.isNewCdrId();
    }

    public static String formatDuration(int seconds) {
        if (seconds <= 0) {
            return "00:00";
        }
        return String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60);
    }
}
