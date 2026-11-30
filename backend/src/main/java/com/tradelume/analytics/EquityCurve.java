package com.tradelume.analytics;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.tradelume.common.Decimals;
import com.tradelume.trade.ClosedTrade;

/** The balance after each closed trade. */
final class EquityCurve {

	static final int MAX_POINTS = 1000;

	private EquityCurve() {
	}

	/** The trades are in the order they closed. */
	static List<Point> of(BigDecimal startBalance, List<ClosedTrade> trades) {
		List<Point> points = new ArrayList<>(trades.size());
		BigDecimal equity = startBalance;
		for (ClosedTrade trade : trades) {
			equity = equity.add(trade.pnl());
			points.add(new Point(trade.closedAt(), Decimals.trim(equity)));
		}
		return (points.size() <= MAX_POINTS) ? points : thin(points);
	}

	/** Keeps the first and last point, and the lowest and highest of equal parts in between. */
	private static List<Point> thin(List<Point> points) {
		List<Point> kept = new ArrayList<>(MAX_POINTS);
		kept.add(points.getFirst());
		int parts = (MAX_POINTS - 2) / 2;
		long inner = points.size() - 2;
		for (int part = 0; part < parts; part++) {
			int start = 1 + (int) (inner * part / parts);
			int end = 1 + (int) (inner * (part + 1) / parts);
			int low = start;
			int high = start;
			for (int i = start + 1; i < end; i++) {
				if (points.get(i).equity().compareTo(points.get(low).equity()) < 0) {
					low = i;
				}
				if (points.get(i).equity().compareTo(points.get(high).equity()) > 0) {
					high = i;
				}
			}
			kept.add(points.get(Math.min(low, high)));
			if (low != high) {
				kept.add(points.get(Math.max(low, high)));
			}
		}
		kept.add(points.getLast());
		return kept;
	}

	record Point(Instant time, BigDecimal equity) {
	}

}
