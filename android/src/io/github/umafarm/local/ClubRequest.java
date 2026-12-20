package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** A local suggestion for a single manual request. The input order is the rotation order. */
final class ClubRequest {
    static final int DEFAULT_GAP = 0;
    static final boolean DEFAULT_ROTATE = true;

    final String item, reason, id;
    private boolean confirmed;

    private ClubRequest(String item, String reason) {
        this.item = item;
        this.reason = reason;
        id = item.isEmpty() ? "" : UUID.randomUUID().toString();
    }

    /** Read pendingId from the current settings, then consume it together with saving item. */
    boolean confirm(String pendingId, boolean published) {
        if (!published || confirmed || id.isEmpty() || !id.equals(pendingId)) return false;
        confirmed = true;
        return true;
    }

    static ClubRequest restock(int aim, String rows, String preferred, int gap, boolean rotate, String last) {
        ClubRequest result = suggest(rows,preferred,gap,rotate,last);
        if (aim <= 0 || result.item.isEmpty() || clean(preferred).isEmpty()) return result;
        int count = parse(rows).get(result.item);
        if (count >= aim) return new ClubRequest("",result.item + " 已有 " + count + " 件，达到目标，本次跳过。");
        return new ClubRequest(result.item,result.reason + "离目标还差 " + (aim-count) + " 件，单次实际请求量以游戏为准。");
    }

    static ClubRequest suggest(String rows, String preferred, int gap, boolean rotate, String last) {
        if (gap < 0) throw new IllegalArgumentException("接近范围不能为负数");
        Map<String, Integer> stock = parse(rows);
        String fixed = clean(preferred);
        if (!fixed.isEmpty()) {
            Integer count = stock.get(fixed);
            if (count == null || count < 0)
                return new ClubRequest("", "指定的「" + fixed + "」未列出或不可请求，请核对清单。");
            if (uncertain(fixed)) return new ClubRequest("", "请先核对并填入指定道具的全名。");
            return new ClubRequest(fixed, "已指定该道具，录入库存 " + count + "。");
        }

        int min = Integer.MAX_VALUE;
        for (int n : stock.values()) if (n >= 0) min = Math.min(min, n);
        List<String> names = new ArrayList<>(stock.keySet());
        // Start after the previous success even if that item is no longer near the minimum.
        int start = rotate ? names.indexOf(last) + 1 : 0;
        for (int i = 0; i < names.size(); i++) {
            String item = names.get((start + i) % names.size());
            int n = stock.get(item);
            if (n < 0 || n - min > gap) continue;
            if (uncertain(item)) return new ClubRequest("", "按当前规则选中「" + item + "」，库存 "
                    + n + "，最低 " + min + "。请对照游戏画面补全该行道具名，再查看建议。");
            String range = gap == 0 ? "只选库存最少的道具" : "与最低库存相差不超过 " + gap + " 件视为并列";
            return new ClubRequest(item, "录入库存 " + n + "，最低 " + min + "。\n" + range
                    + (rotate ? "，并列时按清单轮换。" : "，并列时选清单中第一项。"));
        }
        return new ClubRequest("", "请至少录入一种可请求的道具和库存。");
    }

    private static boolean uncertain(String item) {
        return item.contains("？") || item.contains("?");
    }

    static int parseGap(String text) {
        String value = clean(text);
        return value.isEmpty() ? DEFAULT_GAP : quantity(value, "接近范围");
    }

    private static int quantity(String value, String field) {
        if (value.matches("[0-9０-９]+")) {
            try { return Integer.parseInt(value); }
            catch (NumberFormatException e) { throw new IllegalArgumentException(field + "数值过大"); }
        }
        throw new IllegalArgumentException(field + "应为非负整数");
    }

    private static String clean(String text) {
        return text.replace('　', ' ').replace('\u00a0', ' ').trim();
    }

    static List<String> choices(String rows, boolean ascending) {
        Map<String,Integer> stock = parse(rows);
        List<String> result = new ArrayList<>(stock.keySet());
        result.sort((a,b) -> {
            int x = stock.get(a), y = stock.get(b);
            if (x < 0 || y < 0) return Integer.compare(y,x);
            return ascending ? Integer.compare(x,y) : Integer.compare(y,x);
        });
        return result;
    }

    static String merge(String rows,String read) {
        Map<String,Integer> items=parse(rows);
        items.putAll(parse(read));
        List<String> result=new ArrayList<>();
        for (Map.Entry<String,Integer> e : items.entrySet())
            result.add(e.getKey()+","+(e.getValue()<0 ? "-" : e.getValue()));
        return String.join("\n",result);
    }

    static String change(String rows, String name, String value) {
        if (name.isEmpty() || name.matches(".*[|，,\\s].*") || uncertain(name))
            throw new IllegalArgumentException("请核对道具名，不能有空格、问号或逗号");
        Map<String,Integer> stock = parse(rows);
        if (value.isEmpty()) stock.remove(name);
        else stock.put(name, "-".equals(value) ? -1 : quantity(value,"持有数"));
        List<String> lines = new ArrayList<>();
        for (String item : stock.keySet())
            lines.add(item + "," + (stock.get(item) < 0 ? "-" : stock.get(item)));
        return String.join("\n", lines);
    }

    static Map<String, Integer> parse(String rows) {
        Map<String, Integer> stock = new LinkedHashMap<>();
        String[] lines = rows.split("\\r\\n|\\r|\\n");
        for (int i = 0; i < lines.length; i++) {
            String line = clean(lines[i]);
            if (line.isEmpty()) continue;
            String at = "第 " + (i + 1) + " 行";
            String[] columns = lines[i].split("[\\t,，]", -1);
            if (columns.length == 1) columns = line.split(" +");
            if (columns.length != 2 || clean(columns[0]).isEmpty())
                throw new IllegalArgumentException(at + "请填道具名和库存两列");
            String name = clean(columns[0]);
            if (stock.containsKey(name)) throw new IllegalArgumentException(at + "道具名重复");
            String amount = clean(columns[1]);
            stock.put(name, amount.equals("-") ? -1 : quantity(amount, at + "库存"));
        }
        return stock;
    }
}
