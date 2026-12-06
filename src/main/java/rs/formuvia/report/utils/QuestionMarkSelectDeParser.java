package rs.formuvia.report.utils;

import net.sf.jsqlparser.expression.ExpressionVisitor;
import net.sf.jsqlparser.expression.Function;
import net.sf.jsqlparser.statement.select.TableFunction;
import net.sf.jsqlparser.util.deparser.SelectDeParser;

public class QuestionMarkSelectDeParser extends SelectDeParser {
	public QuestionMarkSelectDeParser(ExpressionVisitor<StringBuilder> expressionVisitor, StringBuilder builder) {
		super(expressionVisitor, builder);
	}

	@Override
	public <S> StringBuilder visit(TableFunction tableFunction, S context) {
		StringBuilder builder = getBuilder();
		if (tableFunction.getPrefix() != null)
			builder.append(tableFunction.getPrefix()).append(" ");
		if (tableFunction.getRowsFromFunctions() != null) {
			builder.append("ROWS FROM (");
			boolean first = true;
			for (Function function : tableFunction.getRowsFromFunctions()) {
				if (!first)
					builder.append(", ");
				function.accept(getExpressionVisitor(), context);
				first = false;
			}
			builder.append(")");
		} else {
			tableFunction.getFunction().accept(getExpressionVisitor(), context);
		}
		if (tableFunction.getWithClause() != null)
			builder.append(" WITH ").append(tableFunction.getWithClause());
		if (tableFunction.getAlias() != null)
			builder.append(tableFunction.getAlias());
		return builder;
	}
}
